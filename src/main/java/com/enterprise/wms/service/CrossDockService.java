package com.enterprise.wms.service;

import com.enterprise.wms.domain.WmsEnums.*;
import com.enterprise.wms.domain.entity.*;
import com.enterprise.wms.dto.CrossDockDtos.CreateCrossDockRequest;
import com.enterprise.wms.repository.*;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class CrossDockService {

    private final CrossDockTaskRepository crossDockTaskRepository;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final SalesOrderRepository salesOrderRepository;
    private final MovementHistoryRepository movementHistoryRepository;

    public CrossDockService(CrossDockTaskRepository crossDockTaskRepository,
                            ProductRepository productRepository,
                            WarehouseRepository warehouseRepository,
                            SalesOrderRepository salesOrderRepository,
                            MovementHistoryRepository movementHistoryRepository) {
        this.crossDockTaskRepository = crossDockTaskRepository;
        this.productRepository = productRepository;
        this.warehouseRepository = warehouseRepository;
        this.salesOrderRepository = salesOrderRepository;
        this.movementHistoryRepository = movementHistoryRepository;
    }

    @Transactional
    public CrossDockTask createCrossDockTask(CreateCrossDockRequest request) {
        Product product = productRepository.findBySku(request.sku())
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + request.sku()));
        Warehouse warehouse = warehouseRepository.findByCode(request.warehouseCode())
                .orElseThrow(() -> new IllegalArgumentException("Warehouse not found: " + request.warehouseCode()));

        CrossDockTask task = new CrossDockTask();
        task.setInboundReference(request.inboundReference());
        task.setProduct(product);
        task.setWarehouse(warehouse);
        task.setQuantity(request.quantity());
        task.setStatus(CrossDockStatus.PENDING);
        task.setReceivingDock(request.receivingDock());
        task.setShippingDock(request.shippingDock());

        if (request.outboundOrderId() != null) {
            SalesOrder order = salesOrderRepository.findById(request.outboundOrderId())
                    .orElseThrow(() -> new IllegalArgumentException("Outbound order not found"));
            task.setOutboundOrder(order);
        }

        return crossDockTaskRepository.save(task);
    }

    @Transactional
    public CrossDockTask advanceStatus(Long taskId) {
        CrossDockTask task = crossDockTaskRepository.findById(taskId)
                .orElseThrow(() -> new IllegalArgumentException("Cross-dock task not found"));

        CrossDockStatus next = switch (task.getStatus()) {
            case PENDING -> CrossDockStatus.IN_TRANSIT;
            case IN_TRANSIT -> CrossDockStatus.AT_STAGING;
            case AT_STAGING -> {
                // Log the cross-dock movement
                MovementHistory movement = new MovementHistory();
                movement.setProduct(task.getProduct());
                movement.setQuantity(task.getQuantity());
                movement.setMovementType(MovementType.CROSS_DOCK);
                movement.setEventTime(LocalDateTime.now());
                movement.setReferenceNo("XDOCK-" + task.getId());
                movement.setPerformedBy("cross-dock-system");
                movementHistoryRepository.save(movement);
                task.setCompletedAt(LocalDateTime.now());
                yield CrossDockStatus.SHIPPED;
            }
            case SHIPPED, CANCELLED ->
                    throw new IllegalStateException("Cross-dock task is already in terminal state: " + task.getStatus());
        };

        task.setStatus(next);
        return crossDockTaskRepository.save(task);
    }

    @Transactional
    public CrossDockTask cancelTask(Long taskId) {
        CrossDockTask task = crossDockTaskRepository.findById(taskId)
                .orElseThrow(() -> new IllegalArgumentException("Cross-dock task not found"));
        if (task.getStatus() == CrossDockStatus.SHIPPED) {
            throw new IllegalStateException("Cannot cancel a shipped cross-dock task");
        }
        task.setStatus(CrossDockStatus.CANCELLED);
        return crossDockTaskRepository.save(task);
    }

    public List<CrossDockTask> listPending() {
        return crossDockTaskRepository.findByStatus(CrossDockStatus.PENDING);
    }

    public List<CrossDockTask> listByWarehouse(Long warehouseId) {
        return crossDockTaskRepository.findByWarehouseIdAndStatus(warehouseId, CrossDockStatus.PENDING);
    }
}
