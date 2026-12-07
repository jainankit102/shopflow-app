package com.shopflow.order.client;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import io.micrometer.observation.ObservationRegistry;

@Configuration 
public class HttpClientsConfig {

    @Bean
    @Primary
    public RestClient.Builder restClientBuilder(ObservationRegistry observationRegistry) {
        return configuredRestClientBuilder(observationRegistry);
    }

    @Bean
    @LoadBalanced
    public RestClient.Builder loadBalancedRestClinetBuilder(ObservationRegistry observationRegistry) {
        return configuredRestClientBuilder(observationRegistry);
    }

    private static RestClient.Builder configuredRestClientBuilder(ObservationRegistry observationRegistry) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build();

        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);

        requestFactory.setReadTimeout(Duration.ofSeconds(2));
        return RestClient.builder().requestFactory(requestFactory).observationRegistry(observationRegistry);
    }

    @Bean
    public CatalogClient catalogClient(@LoadBalanced RestClient.Builder builder){
        return createClient(builder, "http://catalog-service", CatalogClient.class);
    }

    @Bean 
    public InventoryClient inventoryClient(@LoadBalanced RestClient.Builder builder){
        return createClient(builder, "http://inventory-service", InventoryClient.class);
    }


    private static <T> T createClient(RestClient.Builder builder, String baseUrl, Class<T> type){
        RestClient restClient = builder.clone().baseUrl(baseUrl).build();

        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient)).build().createClient(type);
    }

}
