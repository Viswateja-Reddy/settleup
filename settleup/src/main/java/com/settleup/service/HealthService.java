package com.settleup.service;

import java.util.Map;

import org.springframework.stereotype.Service;

@Service
public class HealthService {

    public Map<String, String> getHealthStatus() {

        return Map.of(
                "application", "SettleUp",
                "status", "UP"
        );
    }
}