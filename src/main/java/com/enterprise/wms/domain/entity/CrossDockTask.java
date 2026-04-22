package com.enterprise.wms.domain.entity;

import com.enterprise.wms.domain.WmsEnums.CrossDockStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@Table(name = "cross_dock_task")
public class CrossDockTask {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "inbound_reference", nullable = false)
    private String inboundReference;

    @ManyToOne
    @JoinColumn(name = "outbound_order_id")
    private SalesOrder outboundOrder;

    @ManyToOne(optional = false)
    @JoinColumn(name = "product_id")
    private Product product;

    @ManyToOne(optional = false)
    @JoinColumn(name = "warehouse_id")
    private Warehouse warehouse;

    @Column(nullable = false)
    private Integer quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CrossDockStatus status = CrossDockStatus.PENDING;

    @Column(name = "receiving_dock")
    private String receivingDock;

    @Column(name = "shipping_dock")
    private String shippingDock;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
