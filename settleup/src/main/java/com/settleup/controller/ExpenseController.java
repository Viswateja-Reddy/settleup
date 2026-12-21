package com.settleup.controller;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.settleup.dto.ApiResponse;
import com.settleup.dto.ExpenseRequest;
import com.settleup.dto.ExpenseResponse;
import com.settleup.dto.PagedResponse;
import com.settleup.entity.SplitType;
import com.settleup.service.ExpenseService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/groups/{groupId}/expenses")
public class ExpenseController {

    private final ExpenseService expenseService;

    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ExpenseResponse>> createExpense(
            @PathVariable Long groupId,
            @Valid @RequestBody ExpenseRequest request,
            Authentication authentication) {

        ExpenseResponse expense = expenseService.createExpense(
                groupId, request, authentication.getName()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(
                new ApiResponse<>(
                        true,
                        "Expense created successfully",
                        expense,
                        Instant.now()
                )
        );
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ExpenseResponse>>> getGroupExpenses(
            @PathVariable Long groupId,
            Authentication authentication) {

        List<ExpenseResponse> expenses = expenseService.getGroupExpenses(
                groupId, authentication.getName()
        );

        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Expenses fetched successfully",
                        expenses,
                        Instant.now()
                )
        );
    }

    @GetMapping("/paged")
    public ResponseEntity<ApiResponse<PagedResponse<ExpenseResponse>>> searchGroupExpenses(
            @PathVariable Long groupId,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) Long paidByUserId,
            @RequestParam(required = false) SplitType splitType,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @RequestParam(required = false) Instant startDate,
            @RequestParam(required = false) Instant endDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            Authentication authentication) {

        PagedResponse<ExpenseResponse> expenses = expenseService.searchGroupExpenses(
                groupId, authentication.getName(),
                description, paidByUserId, splitType, category,
                minAmount, maxAmount, startDate, endDate,
                page, size, sortBy, sortDir
        );

        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Expenses fetched successfully",
                        expenses,
                        Instant.now()
                )
        );
    }

    @GetMapping("/{expenseId}")
    public ResponseEntity<ApiResponse<ExpenseResponse>> getExpenseById(
            @PathVariable Long groupId,
            @PathVariable Long expenseId,
            Authentication authentication) {

        ExpenseResponse expense = expenseService.getExpenseById(
                groupId, expenseId, authentication.getName()
        );

        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Expense fetched successfully",
                        expense,
                        Instant.now()
                )
        );
    }

    @PutMapping("/{expenseId}")
    public ResponseEntity<ApiResponse<ExpenseResponse>> updateExpense(
            @PathVariable Long groupId,
            @PathVariable Long expenseId,
            @Valid @RequestBody ExpenseRequest request,
            Authentication authentication) {

        ExpenseResponse expense = expenseService.updateExpense(
                groupId, expenseId, request, authentication.getName()
        );

        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Expense updated successfully",
                        expense,
                        Instant.now()
                )
        );
    }

    @DeleteMapping("/{expenseId}")
    public ResponseEntity<ApiResponse<Void>> deleteExpense(
            @PathVariable Long groupId,
            @PathVariable Long expenseId,
            Authentication authentication) {

        expenseService.deleteExpense(
                groupId, expenseId, authentication.getName()
        );

        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Expense deleted successfully",
                        null,
                        Instant.now()
                )
        );
    }
}
