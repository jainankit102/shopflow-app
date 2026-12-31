package com.shopflow.mcp.config;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

    private SimpleClientHttpRequestFactory requestFactory() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        return factory;
    }

    @Bean("catalogRestClient")
    public RestClient catalogRestClient(
            RestClient.Builder builder,
            @Value("${shopflow.services.catalog-url}") String baseUrl) {
        return builder.baseUrl(baseUrl).requestFactory(requestFactory()).build();
    }

    @Bean("inventoryRestClient")
    public RestClient inventoryRestClient(
            RestClient.Builder builder,
            @Value("${shopflow.services.inventory-url}") String baseUrl) {
        return builder.baseUrl(baseUrl).requestFactory(requestFactory()).build();
    }

    @Bean("orderRestClient")
    public RestClient orderRestClient(
            RestClient.Builder builder,
            @Value("${shopflow.services.order-url}") String baseUrl) {
        return builder.baseUrl(baseUrl).requestFactory(requestFactory()).build();
    }

}
