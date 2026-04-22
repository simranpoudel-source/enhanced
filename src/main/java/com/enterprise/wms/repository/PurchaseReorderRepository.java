package com.enterprise.wms.repository;

import com.enterprise.wms.domain.WmsEnums.OrderStatus;
import com.enterprise.wms.domain.entity.PurchaseReorder;
import com.enterprise.wms.domain.entity.Product;
import com.enterprise.wms.domain.entity.Warehouse;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PurchaseReorderRepository extends JpaRepository<PurchaseReorder, Long> {
    List<PurchaseReorder> findByStatus(OrderStatus status);
    List<PurchaseReorder> findByProductAndWarehouse(Product product, Warehouse warehouse);
    List<PurchaseReorder> findByStatusAndCreatedAtAfter(OrderStatus status, LocalDateTime createdAt);
    Optional<PurchaseReorder> findByPoNo(String poNo);
}
