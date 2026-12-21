package com.settleup.controller;

import java.time.Instant;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.settleup.dto.ApiResponse;
import com.settleup.service.HealthService;

@RestController
@RequestMapping("/api")
public class HealthController {

    private final HealthService healthService;

    public HealthController(HealthService healthService) {
        this.healthService = healthService;
    }

    @GetMapping("/health")
    public ResponseEntity<ApiResponse<Map<String, String>>> checkHealth() {

        Map<String, String> healthData =
                healthService.getHealthStatus();

        ApiResponse<Map<String, String>> response =
                new ApiResponse<>(
                        true,
                        "SettleUp backend is running",
                        healthData,
                        Instant.now()
                );

        return ResponseEntity.ok(response);
    }
}