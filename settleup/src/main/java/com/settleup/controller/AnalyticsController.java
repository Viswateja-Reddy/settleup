package com.settleup.controller;

import java.time.Instant;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.settleup.dto.ApiResponse;
import com.settleup.service.AnalyticsService;
import com.settleup.service.AnalyticsService.GroupAnalyticsResponse;

@RestController
@RequestMapping("/api/groups/{groupId}/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<GroupAnalyticsResponse>> getGroupAnalytics(
            @PathVariable Long groupId,
            Authentication authentication) {

        GroupAnalyticsResponse analytics = analyticsService.getGroupAnalytics(
                groupId, authentication.getName()
        );
        return ResponseEntity.ok(
                new ApiResponse<>(true, "Group analytics fetched successfully", analytics, Instant.now())
        );
    }
}
