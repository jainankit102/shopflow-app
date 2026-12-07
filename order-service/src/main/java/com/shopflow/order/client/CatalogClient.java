package com.shopflow.order.client;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@HttpExchange("/api/products")
public interface CatalogClient {

    @GetExchange("/batch")
    List<ProductInfo> batch(@RequestParam("skus") List<String> skus);
    

     /**
     * TOLERANT READER: we only declare the fields we need and ignore the rest, so catalog-service
     * can add fields without breaking us.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record ProductInfo(String sku, String name, BigDecimal price) {
    }
}
