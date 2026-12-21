package com.settleup.controller;

import java.time.Instant;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.settleup.dto.ApiResponse;
import com.settleup.dto.SimplifiedDebtsResponse;
import com.settleup.service.DebtSimplificationService;

@RestController
@RequestMapping("/api/groups/{groupId}/simplified-debts")
public class DebtSimplificationController {

    private final DebtSimplificationService debtSimplificationService;

    public DebtSimplificationController(DebtSimplificationService debtSimplificationService) {
        this.debtSimplificationService = debtSimplificationService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<SimplifiedDebtsResponse>> getSimplifiedDebts(
            @PathVariable Long groupId,
            Authentication authentication) {

        SimplifiedDebtsResponse response = debtSimplificationService.simplifyGroupDebts(
                groupId, authentication.getName()
        );

        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Simplified debts calculated successfully",
                        response,
                        Instant.now()
                )
        );
    }
}
