package com.enterprise.wms.controller;

import com.enterprise.wms.dto.PurchasingDtos.*;
import com.enterprise.wms.service.PurchasingService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/wms/purchasing")
public class PurchasingController {
    private final PurchasingService purchasingService;

    public PurchasingController(PurchasingService purchasingService) {
        this.purchasingService = purchasingService;
    }

    @GetMapping("/suggest/{productId}/{warehouseId}")
    public ReorderSuggestionResponse suggest(@PathVariable Long productId, @PathVariable Long warehouseId) {
        return purchasingService.calculateReorderSuggestion(productId, warehouseId);
    }

    @PostMapping("/create")
    public PurchaseReorderResponse create(@RequestBody CreatePurchaseReorderRequest request) {
        return purchasingService.createReorderRequest(request);
    }

    @GetMapping("/pending")
    public List<PurchaseReorderResponse> pending() {
        return purchasingService.getPendingReorders();
    }

    @PostMapping("/{id}/approve")
    public PurchaseReorderResponse approve(@PathVariable Long id, @RequestBody ApprovePurchaseReorderRequest request) {
        return purchasingService.approvePurchaseReorder(id, request);
    }

    @PostMapping("/{id}/receive")
    public PurchaseReorderResponse receive(@PathVariable Long id, @RequestBody ReceivePurchaseReorderRequest request) {
        return purchasingService.receivePurchaseReorder(id, request);
    }
}
