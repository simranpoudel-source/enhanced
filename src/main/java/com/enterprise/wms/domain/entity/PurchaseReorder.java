package com.enterprise.wms.domain.entity;

import com.enterprise.wms.domain.WmsEnums.OrderStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Getter
@Setter
public class PurchaseReorder {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String poNo; // Purchase Order Number

    @ManyToOne(optional = false)
    private Product product;

    @ManyToOne(optional = false)
    private Warehouse warehouse;

    private Integer quantityRequested; // Quantity suggested by the auto reorder system
    private Integer quantityApproved; // Quantity after approval

    private Integer currentStockLevel; // Current quantity in inventory
    private Integer reorderPoint; // Reorder level at the time of creation
    private Integer optimalStockLevel; // Target stock level

    @Enumerated(EnumType.STRING)
    private OrderStatus status; // CREATED, APPROVED, RECEIVED, CANCELLED

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "received_at")
    private LocalDateTime receivedAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    private String createdBy;
    private String approvedBy;
    private String receivedBy;

    private String notes;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (updatedAt == null) updatedAt = LocalDateTime.now();
        if (status == null) status = OrderStatus.CREATED;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
