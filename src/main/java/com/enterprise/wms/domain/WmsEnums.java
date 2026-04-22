package com.enterprise.wms.domain;

public class WmsEnums {
    public enum LocationType { STORAGE, PICK_FACE, STAGING, RECEIVING, SHIPPING }
    public enum MovementType { RECEIVE, PUTAWAY, PICK, REPLENISH, ADJUSTMENT, SHIP, TRANSFER_IN, TRANSFER_OUT, CROSS_DOCK, RETURN_RESTOCK }
    public enum OrderStatus { CREATED, PENDING_APPROVAL, PARTIALLY_ALLOCATED, ALLOCATED, PICKED, PACKED, SHIPPED, CANCELLED }
    public enum PickingStrategy { SINGLE, BATCH, WAVE }
    public enum PickingTaskStatus { CREATED, IN_PROGRESS, COMPLETED }
    public enum AlertType { LOW_STOCK, EXPIRY, DEAD_STOCK, REPLENISHMENT, BILLING, RETURN }
    public enum RoleName { ADMIN, MANAGER, WORKER }
    public enum VelocityClass { FAST, MEDIUM, SLOW }
    public enum WeightClass { LIGHT, MEDIUM, HEAVY }

    // 3PL Billing
    public enum BillingType { STORAGE, INBOUND_RECEIVING, PICK_PACK, ACCESSORIAL, PALLET_OUT, LONG_TERM_STORAGE }

    // Returns / Reverse Logistics
    public enum ReturnStatus { INITIATED, INSPECTING, INSPECTED, RESTOCKED, DISPOSED, COMPLETED }
    public enum InspectionResult { SELLABLE, DAMAGED, DEFECTIVE, EXPIRED }
    public enum ReturnDisposition { PENDING, RESTOCK, REFURBISH, DISPOSE, QUARANTINE }

    // Cross-Docking
    public enum CrossDockStatus { PENDING, IN_TRANSIT, AT_STAGING, SHIPPED, CANCELLED }
}
