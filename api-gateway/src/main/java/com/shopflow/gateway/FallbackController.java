package com.shopflow.gateway;

import org.springframework.web.bind.annotation.RestController;

import reactor.core.publisher.Mono;

import java.net.URI;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;


@RestController
public class FallbackController {

    private static final Logger log = LoggerFactory.getLogger(FallbackController.class);
    
    @RequestMapping("/fallback/{service}")
    public Mono<ProblemDetail> fallback(@PathVariable String service){
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, service + " is temporarily unavailable. Please retry in a few seconds.");
        pd.setTitle("Service Unavailable");
        pd.setType(URI.create("https://shopflow.example/errors/service-unavailable"));
        pd.setProperty("code", "SERVICE_UNAVAILABLE");
        pd.setProperty("service", service);

        log.info("Service unavailable error", pd.toString());
        return Mono.just(pd);
    }
    
}
