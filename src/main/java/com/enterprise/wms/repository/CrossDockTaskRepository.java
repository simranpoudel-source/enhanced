package com.enterprise.wms.repository;

import com.enterprise.wms.domain.entity.CrossDockTask;
import com.enterprise.wms.domain.WmsEnums.CrossDockStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CrossDockTaskRepository extends JpaRepository<CrossDockTask, Long> {
    List<CrossDockTask> findByStatus(CrossDockStatus status);
    List<CrossDockTask> findByWarehouseIdAndStatus(Long warehouseId, CrossDockStatus status);
}
