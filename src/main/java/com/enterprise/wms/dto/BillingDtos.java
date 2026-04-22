package com.enterprise.wms.dto;

import java.math.BigDecimal;
import java.util.List;

public class BillingDtos {

    public record CreateClientRequest(
            String clientCode,
            String clientName,
            String contactEmail,
            String billingTariffJson
    ) {}

    public record ClientResponse(
            Long id,
            String clientCode,
            String clientName,
            String contactEmail,
            boolean isActive
    ) {}

    public record BillingRecordResponse(
            Long id,
            String clientCode,
            String billingType,
            String description,
            Integer quantity,
            BigDecimal unitRate,
            BigDecimal totalAmount,
            boolean isInvoiced,
            String createdAt
    ) {}

    public record BillingSummaryResponse(
            String clientCode,
            String clientName,
            String periodStart,
            String periodEnd,
            BigDecimal totalStorageFees,
            BigDecimal totalReceivingFees,
            BigDecimal totalPickPackFees,
            BigDecimal totalAccessorialFees,
            BigDecimal grandTotal,
            List<BillingRecordResponse> lineItems
    ) {}
}
