package com.enterprise.wms.dto;

import java.util.List;

public class ReturnDtos {

    public record CreateReturnRequest(
            String returnNo,
            Long originalOrderId,
            String warehouseCode,
            String clientCode,
            String reason,
            List<ReturnLineRequest> lines
    ) {}

    public record ReturnLineRequest(
            String sku,
            Integer quantity
    ) {}

    public record InspectLineRequest(
            Long lineId,
            String inspectionResult,
            String disposition
    ) {}
}
