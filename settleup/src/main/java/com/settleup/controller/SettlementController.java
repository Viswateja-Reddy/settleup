package com.settleup.controller;

import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.settleup.dto.ApiResponse;
import com.settleup.dto.PagedResponse;
import com.settleup.dto.SettlementRequest;
import com.settleup.dto.SettlementResponse;
import com.settleup.service.SettlementService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/groups/{groupId}/settlements")
public class SettlementController {

    private final SettlementService settlementService;

    public SettlementController(SettlementService settlementService) {
        this.settlementService = settlementService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<SettlementResponse>> recordSettlement(
            @PathVariable Long groupId,
            @Valid @RequestBody SettlementRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            Authentication authentication) {

        SettlementResponse settlement = settlementService.recordSettlement(
                groupId, request, idempotencyKey, authentication.getName()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(
                new ApiResponse<>(
                        true,
                        "Settlement recorded successfully",
                        settlement,
                        Instant.now()
                )
        );
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<SettlementResponse>>> getGroupSettlements(
            @PathVariable Long groupId,
            Authentication authentication) {

        List<SettlementResponse> settlements = settlementService.getGroupSettlements(
                groupId, authentication.getName()
        );

        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Settlements fetched successfully",
                        settlements,
                        Instant.now()
                )
        );
    }

    @GetMapping("/paged")
    public ResponseEntity<ApiResponse<PagedResponse<SettlementResponse>>> getGroupSettlementsPaged(
            @PathVariable Long groupId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            Authentication authentication) {

        PagedResponse<SettlementResponse> settlements = settlementService.getGroupSettlementsPaged(
                groupId, authentication.getName(), page, size, sortBy, sortDir
        );

        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Settlements fetched successfully",
                        settlements,
                        Instant.now()
                )
        );
    }
}
