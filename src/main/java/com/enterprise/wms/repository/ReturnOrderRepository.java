package com.enterprise.wms.repository;

import com.enterprise.wms.domain.entity.ReturnOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ReturnOrderRepository extends JpaRepository<ReturnOrder, Long> {
    Optional<ReturnOrder> findByReturnNo(String returnNo);
}
