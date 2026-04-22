package com.enterprise.wms.controller;

import com.enterprise.wms.domain.entity.Product;
import com.enterprise.wms.repository.ProductRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/wms/products")
public class ProductController {
    private final ProductRepository productRepository;

    public ProductController(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @GetMapping("/lookup")
    public Product lookupBySku(@RequestParam String sku) {
        return productRepository.findBySku(sku).orElse(null);
    }
}
