package com.cvlens.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Uygulamanın ayakta olduğunu doğrulamak için basit sağlık kontrolü endpoint'i.
 * CI/CD pipeline'ı ve deploy sonrası smoke testleri bu endpoint'i kullanır.
 */
@RestController
public class HealthController {

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of(
                "status", "UP",
                "application", "cvlens");
    }
}
