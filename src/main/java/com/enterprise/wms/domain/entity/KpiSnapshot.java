package com.enterprise.wms.domain.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@Table(name = "kpi_snapshot")
public class KpiSnapshot {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "warehouse_id")
    private Warehouse warehouse;

    @Column(name = "snapshot_date", nullable = false)
    private LocalDate snapshotDate;

    @Column(name = "inventory_accuracy_pct", precision = 6, scale = 3)
    private BigDecimal inventoryAccuracyPct;

    @Column(name = "perfect_order_rate_pct", precision = 6, scale = 3)
    private BigDecimal perfectOrderRatePct;

    @Column(name = "dock_to_stock_avg_hours", precision = 8, scale = 2)
    private BigDecimal dockToStockAvgHours;

    @Column(name = "labor_units_per_hour", precision = 8, scale = 2)
    private BigDecimal laborUnitsPerHour;

    @Column(name = "shrinkage_pct", precision = 6, scale = 3)
    private BigDecimal shrinkagePct;

    @Column(name = "throughput_inbound")
    private Integer throughputInbound;

    @Column(name = "throughput_outbound")
    private Integer throughputOutbound;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
