package com.enterprise.wms.service;

import com.enterprise.wms.domain.WmsEnums.*;
import com.enterprise.wms.domain.entity.*;
import com.enterprise.wms.dto.ReturnDtos.*;
import com.enterprise.wms.repository.*;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ReturnService {

    private final ReturnOrderRepository returnOrderRepository;
    private final ReturnOrderLineRepository returnOrderLineRepository;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final SalesOrderRepository salesOrderRepository;
    private final ClientEntityRepository clientEntityRepository;
    private final InventoryRepository inventoryRepository;
    private final MovementHistoryRepository movementHistoryRepository;
    private final LocationRepository locationRepository;

    public ReturnService(ReturnOrderRepository returnOrderRepository,
                         ReturnOrderLineRepository returnOrderLineRepository,
                         ProductRepository productRepository,
                         WarehouseRepository warehouseRepository,
                         SalesOrderRepository salesOrderRepository,
                         ClientEntityRepository clientEntityRepository,
                         InventoryRepository inventoryRepository,
                         MovementHistoryRepository movementHistoryRepository,
                         LocationRepository locationRepository) {
        this.returnOrderRepository = returnOrderRepository;
        this.returnOrderLineRepository = returnOrderLineRepository;
        this.productRepository = productRepository;
        this.warehouseRepository = warehouseRepository;
        this.salesOrderRepository = salesOrderRepository;
        this.clientEntityRepository = clientEntityRepository;
        this.inventoryRepository = inventoryRepository;
        this.movementHistoryRepository = movementHistoryRepository;
        this.locationRepository = locationRepository;
    }

    @Transactional
    public ReturnOrder createReturn(CreateReturnRequest request) {
        Warehouse warehouse = warehouseRepository.findByCode(request.warehouseCode())
                .orElseThrow(() -> new IllegalArgumentException("Warehouse not found: " + request.warehouseCode()));

        ReturnOrder returnOrder = new ReturnOrder();
        returnOrder.setReturnNo(request.returnNo());
        returnOrder.setWarehouse(warehouse);
        returnOrder.setStatus(ReturnStatus.INITIATED);
        returnOrder.setReason(request.reason());

        if (request.originalOrderId() != null) {
            SalesOrder originalOrder = salesOrderRepository.findById(request.originalOrderId())
                    .orElseThrow(() -> new IllegalArgumentException("Original order not found"));
            returnOrder.setOriginalOrder(originalOrder);
        }

        if (request.clientCode() != null) {
            ClientEntity client = clientEntityRepository.findByClientCode(request.clientCode())
                    .orElseThrow(() -> new IllegalArgumentException("Client not found: " + request.clientCode()));
            returnOrder.setClient(client);
        }

        ReturnOrder saved = returnOrderRepository.save(returnOrder);

        for (ReturnLineRequest line : request.lines()) {
            Product product = productRepository.findBySku(line.sku())
                    .orElseThrow(() -> new IllegalArgumentException("Product not found: " + line.sku()));
            ReturnOrderLine returnLine = new ReturnOrderLine();
            returnLine.setReturnOrder(saved);
            returnLine.setProduct(product);
            returnLine.setReturnQty(line.quantity());
            returnLine.setDisposition(ReturnDisposition.PENDING);
            returnOrderLineRepository.save(returnLine);
        }

        return saved;
    }

    @Transactional
    public ReturnOrderLine inspectLine(InspectLineRequest request) {
        ReturnOrderLine line = returnOrderLineRepository.findById(request.lineId())
                .orElseThrow(() -> new IllegalArgumentException("Return line not found: " + request.lineId()));

        line.setInspectionResult(InspectionResult.valueOf(request.inspectionResult().toUpperCase()));
        line.setDisposition(ReturnDisposition.valueOf(request.disposition().toUpperCase()));

        ReturnOrder returnOrder = line.getReturnOrder();
        returnOrder.setStatus(ReturnStatus.INSPECTING);
        returnOrderRepository.save(returnOrder);

        // Check if all lines inspected
        List<ReturnOrderLine> allLines = returnOrderLineRepository.findByReturnOrderId(returnOrder.getId());
        boolean allInspected = allLines.stream()
                .allMatch(l -> l.getInspectionResult() != null);
        if (allInspected) {
            returnOrder.setStatus(ReturnStatus.INSPECTED);
            returnOrderRepository.save(returnOrder);
        }

        return returnOrderLineRepository.save(line);
    }

    @Transactional
    public ReturnOrder processDispositions(Long returnOrderId) {
        ReturnOrder returnOrder = returnOrderRepository.findById(returnOrderId)
                .orElseThrow(() -> new IllegalArgumentException("Return order not found"));

        if (returnOrder.getStatus() != ReturnStatus.INSPECTED) {
            throw new IllegalStateException("All lines must be inspected before processing dispositions");
        }

        List<ReturnOrderLine> lines = returnOrderLineRepository.findByReturnOrderId(returnOrderId);
        boolean hasRestock = false;

        for (ReturnOrderLine line : lines) {
            if (line.getDisposition() == ReturnDisposition.RESTOCK) {
                hasRestock = true;
                // Restock: add back to inventory
                List<Inventory> existing = inventoryRepository.findByProductAndWarehouseAndQuantityGreaterThan(
                        line.getProduct(), returnOrder.getWarehouse(), -1);

                if (!existing.isEmpty()) {
                    Inventory inv = existing.get(0);
                    inv.setQuantity(inv.getQuantity() + line.getReturnQty());
                    inventoryRepository.save(inv);
                } else {
                    Inventory newInv = new Inventory();
                    newInv.setProduct(line.getProduct());
                    newInv.setWarehouse(returnOrder.getWarehouse());
                    newInv.setQuantity(line.getReturnQty());
                    newInv.setReservedQty(0);
                    inventoryRepository.save(newInv);
                }

                // Log return restock movement
                MovementHistory movement = new MovementHistory();
                movement.setProduct(line.getProduct());
                movement.setQuantity(line.getReturnQty());
                movement.setMovementType(MovementType.RETURN_RESTOCK);
                movement.setEventTime(LocalDateTime.now());
                movement.setReferenceNo("RET-" + returnOrder.getReturnNo());
                movement.setPerformedBy("return-system");
                movementHistoryRepository.save(movement);
            }
            // DISPOSE and QUARANTINE lines are just marked - no inventory change
        }

        returnOrder.setStatus(hasRestock ? ReturnStatus.RESTOCKED : ReturnStatus.COMPLETED);
        return returnOrderRepository.save(returnOrder);
    }

    public List<ReturnOrder> listReturns() {
        return returnOrderRepository.findAll();
    }

    public ReturnOrder getReturn(Long id) {
        return returnOrderRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Return order not found: " + id));
    }
}
