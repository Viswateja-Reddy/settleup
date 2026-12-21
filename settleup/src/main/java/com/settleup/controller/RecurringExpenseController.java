package com.settleup.controller;

import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.settleup.dto.ApiResponse;
import com.settleup.service.RecurringExpenseService;
import com.settleup.service.RecurringExpenseService.RecurringExpenseRequest;
import com.settleup.service.RecurringExpenseService.RecurringExpenseResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/groups/{groupId}/recurring-expenses")
public class RecurringExpenseController {

    private final RecurringExpenseService recurringExpenseService;

    public RecurringExpenseController(RecurringExpenseService recurringExpenseService) {
        this.recurringExpenseService = recurringExpenseService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RecurringExpenseResponse>> create(
            @PathVariable Long groupId,
            @Valid @RequestBody RecurringExpenseRequest request,
            Authentication authentication) {

        RecurringExpenseResponse created = recurringExpenseService.createRecurringExpense(
                groupId, request, authentication.getName()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(
                new ApiResponse<>(true, "Recurring expense created successfully", created, Instant.now())
        );
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<RecurringExpenseResponse>>> list(
            @PathVariable Long groupId,
            Authentication authentication) {

        List<RecurringExpenseResponse> list = recurringExpenseService.getRecurringExpenses(
                groupId, authentication.getName()
        );
        return ResponseEntity.ok(
                new ApiResponse<>(true, "Recurring expenses fetched successfully", list, Instant.now())
        );
    }

    @PatchMapping("/{recurringId}/deactivate")
    public ResponseEntity<ApiResponse<RecurringExpenseResponse>> deactivate(
            @PathVariable Long groupId,
            @PathVariable Long recurringId,
            Authentication authentication) {

        RecurringExpenseResponse updated = recurringExpenseService.deactivateRecurringExpense(
                groupId, recurringId, authentication.getName()
        );
        return ResponseEntity.ok(
                new ApiResponse<>(true, "Recurring expense deactivated successfully", updated, Instant.now())
        );
    }
}
