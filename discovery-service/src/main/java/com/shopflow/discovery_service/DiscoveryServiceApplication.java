package com.shopflow.discovery_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

/**
 * SERVICE DISCOVERY (service registry).
 *
 * <p>Every service registers "I am order-service, reachable at 172.18.0.7:8083" on startup and
 * renews that lease with a heartbeat every few seconds. Callers ask the registry for the live
 * instances of a name and load-balance across them, so nobody hard-codes IP addresses and replicas
 * can come and go. Dashboard: http://localhost:8761
 *
 * <p>On Kubernetes you would usually drop Eureka: Kubernetes Services + DNS provide the same thing.
 */
@SpringBootApplication
@EnableEurekaServer
public class DiscoveryServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(DiscoveryServiceApplication.class, args);
	}

}
