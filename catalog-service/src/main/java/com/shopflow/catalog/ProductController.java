package com.shopflow.catalog;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import org.springframework.web.bind.annotation.RequestParam;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;
    private final ChaosMonkey chaos;


    public ProductController(ProductService productService, ChaosMonkey chaos) {
        this.productService = productService;
        this.chaos = chaos;
    }

    @GetMapping
    public Page<ProductDto> list(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return productService.list(page, size);
    }   

    @GetMapping("/{sku}")
    public ResponseEntity<ProductDto> getProduct(@PathVariable String sku) {
        ProductDto product = productService.get(sku);
        return ResponseEntity.ok(product);
    }

     public record PriceChange(@NotNull @DecimalMin(value = "0.01") BigDecimal price) {
    }

    @PutMapping("/{sku}/changePrice")
    public ProductDto changePrice(@PathVariable String sku, @RequestBody PriceChange body) {
        return productService.changePrice(sku, body.price());
        // return ResponseEntity.ok(updatedProduct);
    }

     /** Used by order-service: GET /api/products/batch?skus=KB-001,MS-002 */
    @GetMapping("/batch")
    public List<ProductDto> batch(@RequestParam List<String> skus) {
        chaos.maybeMisbehave();
        return productService.getAll(skus);
    }

       /** DEMO ONLY: POST /api/products/_chaos?failureRate=0.7&latencyMs=0 */
    @PostMapping("/_chaos")
    public Map<String, String> chaos(@RequestParam double failureRate,
                                     @RequestParam(defaultValue = "0") long latencyMs) {
        chaos.configure(failureRate, latencyMs);
        return Map.of("chaos", chaos.describe());
    }


}
