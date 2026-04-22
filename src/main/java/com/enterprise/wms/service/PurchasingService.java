package com.enterprise.wms.service;

import com.enterprise.wms.domain.WmsEnums.AlertType;
import com.enterprise.wms.domain.WmsEnums.OrderStatus;
import com.enterprise.wms.domain.WmsEnums.MovementType;
import com.enterprise.wms.domain.entity.*;
import com.enterprise.wms.dto.PurchasingDtos.*;
import com.enterprise.wms.repository.*;
import jakarta.transaction.Transactional;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class PurchasingService {
    private final PurchaseReorderRepository purchaseReorderRepository;
    private final InventoryRepository inventoryRepository;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final AlertRepository alertRepository;
    private final MovementHistoryRepository movementHistoryRepository;

    public PurchasingService(
            PurchaseReorderRepository purchaseReorderRepository,
            InventoryRepository inventoryRepository,
            ProductRepository productRepository,
            WarehouseRepository warehouseRepository,
            AlertRepository alertRepository,
            MovementHistoryRepository movementHistoryRepository) {
        this.purchaseReorderRepository = purchaseReorderRepository;
        this.inventoryRepository = inventoryRepository;
        this.productRepository = productRepository;
        this.warehouseRepository = warehouseRepository;
        this.alertRepository = alertRepository;
        this.movementHistoryRepository = movementHistoryRepository;
    }

    /**
     * REQUIREMENT 1: Auto Reorder Suggestion
     * Calculates how many units should be purchased based on current inventory vs. reorder point.
     * Formula: suggestedQty = optimalStockLevel - currentStockLevel
     * (where optimalStockLevel = reorderLevel * 2, or can be configured per product)
     */
    public ReorderSuggestionResponse calculateReorderSuggestion(Long productId, Long warehouseId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + productId));
        Warehouse warehouse = warehouseRepository.findById(warehouseId)
                .orElseThrow(() -> new IllegalArgumentException("Warehouse not found: " + warehouseId));

        // Get current stock level from inventory
        Integer currentStock = inventoryRepository.findAll().stream()
                .filter(inv -> inv.getProduct().getId().equals(productId)
                        && inv.getWarehouse().getId().equals(warehouseId))
                .mapToInt(inv -> inv.getQuantity() != null ? inv.getQuantity() : 0)
                .sum();

        int reorderPoint = product.getReorderLevel() != null ? product.getReorderLevel() : 50;
        int optimalStockLevel = reorderPoint * 2; // Conservative: 2x the reorder point

        int suggestedQuantity = Math.max(0, optimalStockLevel - currentStock);
        String rationale = buildReorderRationale(currentStock, reorderPoint, optimalStockLevel, suggestedQuantity);

        return new ReorderSuggestionResponse(
                productId,
                product.getSku(),
                product.getName(),
                currentStock,
                reorderPoint,
                optimalStockLevel,
                suggestedQuantity,
                rationale
        );
    }

    private String buildReorderRationale(int currentStock, int reorderPoint, int optimalLevel, int suggestion) {
        if (currentStock < reorderPoint) {
            return String.format("Stock (%d units) is below reorder point (%d). Recommend ordering %d units to reach optimal level (%d).",
                    currentStock, reorderPoint, suggestion, optimalLevel);
        } else if (currentStock < optimalLevel) {
            return String.format("Stock (%d units) is between reorder point (%d) and optimal level (%d). Consider ordering %d units.",
                    currentStock, reorderPoint, optimalLevel, suggestion);
        } else {
            return String.format("Stock (%d units) is at or above optimal level (%d). No immediate restock needed.",
                    currentStock, optimalLevel);
        }
    }

    /**
     * Creates a purchase reorder request with status PENDING_APPROVAL (mapped to OrderStatus.CREATED)
     */
    @Transactional
    public PurchaseReorderResponse createReorderRequest(CreatePurchaseReorderRequest request) {
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new IllegalArgumentException("Product not found"));
        Warehouse warehouse = warehouseRepository.findById(request.warehouseId())
                .orElseThrow(() -> new IllegalArgumentException("Warehouse not found"));

        // Get current stock
        Integer currentStock = inventoryRepository.findAll().stream()
                .filter(inv -> inv.getProduct().getId().equals(product.getId())
                        && inv.getWarehouse().getId().equals(warehouse.getId()))
                .mapToInt(inv -> inv.getQuantity() != null ? inv.getQuantity() : 0)
                .sum();

        int reorderPoint = product.getReorderLevel() != null ? product.getReorderLevel() : 50;
        int optimalStockLevel = reorderPoint * 2;

        PurchaseReorder purchaseReorder = new PurchaseReorder();
        purchaseReorder.setPoNo("PO-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        purchaseReorder.setProduct(product);
        purchaseReorder.setWarehouse(warehouse);
        purchaseReorder.setQuantityRequested(request.quantityRequested());
        purchaseReorder.setCurrentStockLevel(currentStock);
        purchaseReorder.setReorderPoint(reorderPoint);
        purchaseReorder.setOptimalStockLevel(optimalStockLevel);
        purchaseReorder.setStatus(OrderStatus.PENDING_APPROVAL);
        purchaseReorder.setCreatedBy(request.createdBy());
        purchaseReorder.setNotes(request.notes());

        PurchaseReorder saved = purchaseReorderRepository.save(purchaseReorder);

        // Create an ALERT for the purchase request
        Alert alert = new Alert();
        alert.setAlertType(AlertType.REPLENISHMENT);
        alert.setMessage(String.format("New purchase order %s created for %s: %d units requested",
                saved.getPoNo(), product.getSku(), request.quantityRequested()));
        alert.setSeverity("MEDIUM");
        alert.setResolved(false);
        alert.setCreatedAt(LocalDateTime.now());
        alertRepository.save(alert);

        return toPurchaseReorderResponse(saved);
    }

    /**
     * REQUIREMENT 2: Auto Reorder Request (Scheduled Task)
     * Runs periodically (every 6 hours) to check inventory levels and auto-create POs.
     * Triggered when stock drops below threshold.
     */
    @Scheduled(cron = "0 0 */6 * * ?") // Every 6 hours
    @Transactional
    public void autoGenerateReorderRequests() {
        List<Inventory> inventories = inventoryRepository.findAll();

        for (Inventory inventory : inventories) {
            if (inventory.getProduct() == null || inventory.getWarehouse() == null) continue;

            Product product = inventory.getProduct();
            Warehouse warehouse = inventory.getWarehouse();
            int currentQty = inventory.getQuantity() != null ? inventory.getQuantity() : 0;
            int reorderLevel = product.getReorderLevel() != null ? product.getReorderLevel() : 50;

            // Check if stock is below reorder point
            if (currentQty <= reorderLevel) {
                // Check if there's already a pending PO for this product-warehouse combo
                List<PurchaseReorder> existingPending = purchaseReorderRepository
                        .findByProductAndWarehouse(product, warehouse).stream()
                        .filter(po -> po.getStatus() == OrderStatus.CREATED || po.getStatus() == OrderStatus.PENDING_APPROVAL || po.getStatus() == OrderStatus.PARTIALLY_ALLOCATED)
                        .toList();

                if (!existingPending.isEmpty()) {
                    continue; // Skip if already has pending order
                }

                // Calculate optimal quantity
                int optimalStockLevel = reorderLevel * 2;
                int suggestedQty = Math.max(reorderLevel * 3, optimalStockLevel - currentQty);

                // Auto-create Purchase Request
                PurchaseReorder reorder = new PurchaseReorder();
                reorder.setPoNo("AUTO-PO-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
                reorder.setProduct(product);
                reorder.setWarehouse(warehouse);
                reorder.setQuantityRequested(suggestedQty);
                reorder.setCurrentStockLevel(currentQty);
                reorder.setReorderPoint(reorderLevel);
                reorder.setOptimalStockLevel(optimalStockLevel);
                reorder.setStatus(OrderStatus.PENDING_APPROVAL);
                reorder.setCreatedBy("SYSTEM_AUTO_REORDER");
                reorder.setNotes("Auto-generated: Stock dropped below " + reorderLevel);

                PurchaseReorder saved = purchaseReorderRepository.save(reorder);

                // Create LOW_STOCK alert
                Alert alert = new Alert();
                alert.setAlertType(AlertType.LOW_STOCK);
                alert.setMessage(String.format(
                        "Stock alert: %s in %s dropped to %d units (threshold: %d). PO %s created automatically.",
                        product.getSku(), warehouse.getCode(), currentQty, reorderLevel, saved.getPoNo()
                ));
                alert.setSeverity("HIGH");
                alert.setResolved(false);
                alert.setCreatedAt(LocalDateTime.now());
                alertRepository.save(alert);
            }
        }
    }

    @Transactional
    public PurchaseReorderResponse approvePurchaseReorder(Long purchaseReorderId, ApprovePurchaseReorderRequest request) {
        PurchaseReorder reorder = purchaseReorderRepository.findById(purchaseReorderId)
                .orElseThrow(() -> new IllegalArgumentException("Purchase order not found"));

        reorder.setQuantityApproved(request.quantityApproved());
        reorder.setApprovedBy(request.approvedBy());
        reorder.setApprovedAt(LocalDateTime.now());
        reorder.setStatus(OrderStatus.ALLOCATED);

        PurchaseReorder saved = purchaseReorderRepository.save(reorder);
        return toPurchaseReorderResponse(saved);
    }

    @Transactional
    public PurchaseReorderResponse receivePurchaseReorder(Long purchaseReorderId, ReceivePurchaseReorderRequest request) {
        PurchaseReorder reorder = purchaseReorderRepository.findById(purchaseReorderId)
                .orElseThrow(() -> new IllegalArgumentException("Purchase order not found"));

        reorder.setReceivedBy(request.receivedBy());
        reorder.setReceivedAt(LocalDateTime.now());
        reorder.setStatus(OrderStatus.SHIPPED);

        PurchaseReorder saved = purchaseReorderRepository.save(reorder);

        // Log movement history for the receipt
        MovementHistory movement = new MovementHistory();
        movement.setProduct(reorder.getProduct());
        movement.setQuantity(request.quantityReceived());
        movement.setMovementType(MovementType.RECEIVE);
        movement.setEventTime(LocalDateTime.now());
        movement.setPerformedBy(request.receivedBy());
        movement.setReferenceNo(reorder.getPoNo());
        movementHistoryRepository.save(movement);

        return toPurchaseReorderResponse(saved);
    }

    public List<PurchaseReorderResponse> getPendingReorders() {
        return purchaseReorderRepository.findByStatus(OrderStatus.PENDING_APPROVAL).stream()
                .map(this::toPurchaseReorderResponse)
                .toList();
    }

    private PurchaseReorderResponse toPurchaseReorderResponse(PurchaseReorder reorder) {
        return new PurchaseReorderResponse(
                reorder.getId(),
                reorder.getPoNo(),
                reorder.getProduct().getId(),
                reorder.getProduct().getSku(),
                reorder.getProduct().getName(),
                reorder.getWarehouse().getId(),
                reorder.getQuantityRequested(),
                reorder.getQuantityApproved(),
                reorder.getCurrentStockLevel(),
                reorder.getReorderPoint(),
                reorder.getOptimalStockLevel(),
                reorder.getStatus().toString(),
                reorder.getCreatedAt(),
                reorder.getApprovedAt(),
                reorder.getCreatedBy(),
                reorder.getApprovedBy(),
                reorder.getNotes()
        );
    }
}
