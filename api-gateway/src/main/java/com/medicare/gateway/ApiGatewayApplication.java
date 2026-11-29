package com.medicare.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * API Gateway - the single front door for every request.
 *
 * Responsibilities:
 *  1. Validate the JWT once, centrally, so each service does not have to.
 *  2. Route the request to the right service, found through Eureka.
 *  3. Load balance automatically when a service runs more than one instance
 *     (that is what the "lb://" prefix in application.yml means).
 */
@SpringBootApplication
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
