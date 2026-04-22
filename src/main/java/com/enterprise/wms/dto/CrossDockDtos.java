package com.enterprise.wms.dto;

public class CrossDockDtos {

    public record CreateCrossDockRequest(
            String inboundReference,
            Long outboundOrderId,
            String sku,
            String warehouseCode,
            Integer quantity,
            String receivingDock,
            String shippingDock
    ) {}
}
