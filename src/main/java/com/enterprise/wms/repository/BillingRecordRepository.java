package com.enterprise.wms.repository;

import com.enterprise.wms.domain.entity.BillingRecord;
import com.enterprise.wms.domain.entity.ClientEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface BillingRecordRepository extends JpaRepository<BillingRecord, Long> {
    List<BillingRecord> findByClientAndIsInvoicedFalse(ClientEntity client);
    Page<BillingRecord> findByClient(ClientEntity client, Pageable pageable);
    List<BillingRecord> findByClientAndBillingPeriodStartGreaterThanEqualAndBillingPeriodEndLessThanEqual(
            ClientEntity client, LocalDate start, LocalDate end);
}
