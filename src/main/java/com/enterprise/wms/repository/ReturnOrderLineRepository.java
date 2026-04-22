package com.enterprise.wms.repository;

import com.enterprise.wms.domain.entity.ReturnOrderLine;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReturnOrderLineRepository extends JpaRepository<ReturnOrderLine, Long> {
    List<ReturnOrderLine> findByReturnOrderId(Long returnOrderId);
}
