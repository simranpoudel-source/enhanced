package com.enterprise.wms.dto;

import java.time.LocalDateTime;

public class PurchasingDtos {

    public record ReorderSuggestionRequest(
            Long productId,
            Long warehouseId
    ) {}

    public record ReorderSuggestionResponse(
            Long productId,
            String sku,
            String productName,
            Integer currentStock,
            Integer reorderPoint,
            Integer optimalStockLevel,
            Integer suggestedQuantity,
            String rationale
    ) {}

    public record CreatePurchaseReorderRequest(
            Long productId,
            Long warehouseId,
            Integer quantityRequested,
            String notes,
            String createdBy
    ) {}

    public record PurchaseReorderResponse(
            Long id,
            String poNo,
            Long productId,
            String sku,
            String productName,
            Long warehouseId,
            Integer quantityRequested,
            Integer quantityApproved,
            Integer currentStockLevel,
            Integer reorderPoint,
            Integer optimalStockLevel,
            String status,
            LocalDateTime createdAt,
            LocalDateTime approvedAt,
            String createdBy,
            String approvedBy,
            String notes
    ) {}

    public record ApprovePurchaseReorderRequest(
            Integer quantityApproved,
            String approvedBy
    ) {}

    public record ReceivePurchaseReorderRequest(
            Integer quantityReceived,
            String receivedBy,
            String lotNo
    ) {}
}
