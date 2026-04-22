package com.enterprise.wms.repository;

import com.enterprise.wms.domain.entity.KpiSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface KpiSnapshotRepository extends JpaRepository<KpiSnapshot, Long> {
    List<KpiSnapshot> findByWarehouseIdAndSnapshotDateBetweenOrderBySnapshotDateDesc(
            Long warehouseId, LocalDate start, LocalDate end);
    List<KpiSnapshot> findBySnapshotDateOrderByWarehouseId(LocalDate date);
}
