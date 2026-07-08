package com.distribuidos.inventarioservice.controller;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class EstadoController {

    @Value("${spring.application.name}")
    private String applicationName;

    @Value("${server.port}")
    private String port;

    @Value("${app.instance-name}")
    private String instanceName;

    @GetMapping("/api/estado")
    public Map<String, String> estado() {
        return Map.of(
                "service", applicationName,
                "instance", instanceName,
                "port", port,
                "status", "UP"
        );
    }
}
