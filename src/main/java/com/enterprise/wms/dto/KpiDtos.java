package com.enterprise.wms.dto;

import java.math.BigDecimal;

public class KpiDtos {

    public record KpiResponse(
            String warehouseCode,
            String snapshotDate,
            BigDecimal inventoryAccuracyPct,
            BigDecimal perfectOrderRatePct,
            BigDecimal dockToStockAvgHours,
            BigDecimal laborUnitsPerHour,
            BigDecimal shrinkagePct,
            Integer throughputInbound,
            Integer throughputOutbound
    ) {}

    public record KpiSummary(
            long totalOrders,
            long shippedOrders,
            long perfectOrders,
            BigDecimal perfectOrderRatePct,
            long totalMovements,
            long adjustmentMovements,
            BigDecimal shrinkagePct,
            int totalProducts,
            int lowStockProducts,
            BigDecimal inventoryAccuracyPct
    ) {}
}
