package com.shopflow.order.client;

import java.util.List;

import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@HttpExchange("/api/inventory")
public interface InventoryClient {

    @GetExchange ("/availability")
    List<Stock> availability(@RequestParam("skus") List<String> skus);

    @JsonIgnoreProperties (ignoreUnknown = true)
    record Stock(String sku, int available) {
        
    }
}
