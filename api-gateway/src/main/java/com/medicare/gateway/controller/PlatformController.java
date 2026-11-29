package com.medicare.gateway.controller;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/platform")
public class PlatformController {
    private final DiscoveryClient discoveryClient;

    public PlatformController(DiscoveryClient discoveryClient) {
        this.discoveryClient = discoveryClient;
    }

    @GetMapping("/services")
    public List<Map<String, Object>> services() {
        List<Map<String, Object>> discovered = discoveryClient.getServices().stream().sorted().map(serviceId -> {
            List<ServiceInstance> instances = discoveryClient.getInstances(serviceId);
            List<Map<String, Object>> instanceData = instances.stream().map(instance -> Map.<String, Object>of(
                "instanceId", instance.getInstanceId() == null ? "unknown" : instance.getInstanceId(),
                "host", instance.getHost() == null ? "unknown" : instance.getHost(),
                "port", instance.getPort(),
                "secure", instance.isSecure(),
                "status", "UP"
            )).collect(Collectors.toList());
            return Map.<String, Object>of(
                "serviceId", serviceId,
                "status", instanceData.isEmpty() ? "DOWN" : "UP",
                "instances", instanceData,
                "instanceCount", instanceData.size()
            );
        }).collect(Collectors.toList());
        // Eureka is the registry itself, so it is not expected to register as a client.
        discovered.add(Map.of("serviceId", "EUREKA-SERVER", "status", "UP", "instanceCount", 1,
            "instances", List.of(Map.of("instanceId", "eureka-server", "host", "localhost", "port", 8761, "secure", false, "status", "UP"))));
        return discovered;
    }
}
