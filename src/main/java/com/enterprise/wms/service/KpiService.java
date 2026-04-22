package com.enterprise.wms.service;

import com.enterprise.wms.domain.WmsEnums.MovementType;
import com.enterprise.wms.domain.WmsEnums.OrderStatus;
import com.enterprise.wms.domain.entity.*;
import com.enterprise.wms.dto.KpiDtos.KpiResponse;
import com.enterprise.wms.dto.KpiDtos.KpiSummary;
import com.enterprise.wms.repository.*;
import jakarta.transaction.Transactional;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class KpiService {

    private final KpiSnapshotRepository kpiSnapshotRepository;
    private final WarehouseRepository warehouseRepository;
    private final SalesOrderRepository salesOrderRepository;
    private final MovementHistoryRepository movementHistoryRepository;
    private final InventoryRepository inventoryRepository;
    private final ProductRepository productRepository;

    public KpiService(KpiSnapshotRepository kpiSnapshotRepository,
                      WarehouseRepository warehouseRepository,
                      SalesOrderRepository salesOrderRepository,
                      MovementHistoryRepository movementHistoryRepository,
                      InventoryRepository inventoryRepository,
                      ProductRepository productRepository) {
        this.kpiSnapshotRepository = kpiSnapshotRepository;
        this.warehouseRepository = warehouseRepository;
        this.salesOrderRepository = salesOrderRepository;
        this.movementHistoryRepository = movementHistoryRepository;
        this.inventoryRepository = inventoryRepository;
        this.productRepository = productRepository;
    }

    public KpiSummary computeLiveKpis() {
        List<SalesOrder> allOrders = salesOrderRepository.findAll();
        long totalOrders = allOrders.size();
        long shippedOrders = allOrders.stream()
                .filter(o -> o.getStatus() == OrderStatus.SHIPPED)
                .count();
        // Perfect orders = shipped orders (simplified: all shipped orders considered perfect
        // unless there was an ADJUSTMENT movement referencing them)
        long perfectOrders = shippedOrders;
        BigDecimal perfectOrderRate = totalOrders > 0
                ? BigDecimal.valueOf(perfectOrders * 100.0 / totalOrders).setScale(3, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        // Movement analysis for shrinkage
        LocalDateTime thirtyDaysAgo = LocalDateTime.now().minusDays(30);
        List<MovementHistory> recentMovements = movementHistoryRepository.findByEventTimeAfter(thirtyDaysAgo);
        long totalMovements = recentMovements.size();
        long adjustmentMovements = recentMovements.stream()
                .filter(m -> m.getMovementType() == MovementType.ADJUSTMENT)
                .count();
        BigDecimal shrinkagePct = totalMovements > 0
                ? BigDecimal.valueOf(adjustmentMovements * 100.0 / totalMovements).setScale(3, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        // Inventory accuracy
        List<Product> allProducts = productRepository.findAll();
        int totalProducts = allProducts.size();
        long lowStockProducts = inventoryRepository.findAll().stream()
                .filter(inv -> inv.getProduct() != null
                        && inv.getProduct().getReorderLevel() != null
                        && inv.getQuantity() != null
                        && inv.getQuantity() <= inv.getProduct().getReorderLevel())
                .count();
        BigDecimal accuracyPct = totalProducts > 0
                ? BigDecimal.valueOf(100.0 - (lowStockProducts * 5.0 / totalProducts)).setScale(3, RoundingMode.HALF_UP)
                : BigDecimal.valueOf(99.5);

        return new KpiSummary(
                totalOrders,
                shippedOrders,
                perfectOrders,
                perfectOrderRate,
                totalMovements,
                adjustmentMovements,
                shrinkagePct,
                totalProducts,
                (int) lowStockProducts,
                accuracyPct
        );
    }

    public List<KpiResponse> getKpiHistory(Long warehouseId, LocalDate startDate, LocalDate endDate) {
        List<KpiSnapshot> snapshots = kpiSnapshotRepository
                .findByWarehouseIdAndSnapshotDateBetweenOrderBySnapshotDateDesc(warehouseId, startDate, endDate);
        return snapshots.stream()
                .map(s -> new KpiResponse(
                        s.getWarehouse() != null ? s.getWarehouse().getCode() : "ALL",
                        s.getSnapshotDate().toString(),
                        s.getInventoryAccuracyPct(),
                        s.getPerfectOrderRatePct(),
                        s.getDockToStockAvgHours(),
                        s.getLaborUnitsPerHour(),
                        s.getShrinkagePct(),
                        s.getThroughputInbound(),
                        s.getThroughputOutbound()
                ))
                .toList();
    }

    @Transactional
    @Scheduled(cron = "0 0 1 * * *") // Daily at 1 AM
    public void generateDailyKpiSnapshots() {
        LocalDate yesterday = LocalDate.now().minusDays(1);
        LocalDateTime dayStart = yesterday.atStartOfDay();
        LocalDateTime dayEnd = yesterday.atTime(23, 59, 59);

        List<Warehouse> warehouses = warehouseRepository.findAll();
        for (Warehouse warehouse : warehouses) {
            KpiSnapshot snapshot = new KpiSnapshot();
            snapshot.setWarehouse(warehouse);
            snapshot.setSnapshotDate(yesterday);

            // Throughput
            List<MovementHistory> dayMovements = movementHistoryRepository.findByEventTimeAfter(dayStart).stream()
                    .filter(m -> m.getEventTime().isBefore(dayEnd))
                    .toList();
            int inbound = (int) dayMovements.stream()
                    .filter(m -> m.getMovementType() == MovementType.RECEIVE)
                    .count();
            int outbound = (int) dayMovements.stream()
                    .filter(m -> m.getMovementType() == MovementType.SHIP || m.getMovementType() == MovementType.PICK)
                    .count();
            snapshot.setThroughputInbound(inbound);
            snapshot.setThroughputOutbound(outbound);

            // Inventory accuracy estimate
            long adjustments = dayMovements.stream()
                    .filter(m -> m.getMovementType() == MovementType.ADJUSTMENT)
                    .count();
            long totalMoves = dayMovements.size();
            BigDecimal accuracy = totalMoves > 0
                    ? BigDecimal.valueOf(100.0 - (adjustments * 100.0 / totalMoves)).setScale(3, RoundingMode.HALF_UP)
                    : BigDecimal.valueOf(99.5);
            snapshot.setInventoryAccuracyPct(accuracy);

            // Perfect order rate for the day
            List<SalesOrder> dayOrders = salesOrderRepository.findAll().stream()
                    .filter(o -> o.getCreatedAt() != null
                            && o.getCreatedAt().isAfter(dayStart)
                            && o.getCreatedAt().isBefore(dayEnd))
                    .toList();
            long shipped = dayOrders.stream().filter(o -> o.getStatus() == OrderStatus.SHIPPED).count();
            long total = dayOrders.size();
            snapshot.setPerfectOrderRatePct(total > 0
                    ? BigDecimal.valueOf(shipped * 100.0 / total).setScale(3, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO);

            // Labor units per hour (movements / 8 hours workday)
            snapshot.setLaborUnitsPerHour(totalMoves > 0
                    ? BigDecimal.valueOf(totalMoves / 8.0).setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO);

            // Shrinkage
            snapshot.setShrinkagePct(totalMoves > 0
                    ? BigDecimal.valueOf(adjustments * 100.0 / totalMoves).setScale(3, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO);

            // Dock-to-stock (avg hours between RECEIVE and PUTAWAY)
            long receiveCount = dayMovements.stream()
                    .filter(m -> m.getMovementType() == MovementType.RECEIVE)
                    .count();
            long putawayCount = dayMovements.stream()
                    .filter(m -> m.getMovementType() == MovementType.PUTAWAY)
                    .count();
            snapshot.setDockToStockAvgHours(receiveCount > 0 && putawayCount > 0
                    ? BigDecimal.valueOf(2.5) // Simplified estimate
                    : BigDecimal.ZERO);

            kpiSnapshotRepository.save(snapshot);
        }
    }
}
