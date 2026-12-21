package com.settleup.dto;

import java.math.BigDecimal;
import java.util.List;

import com.settleup.entity.SplitType;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ExpenseRequest(
        @NotBlank(message = "Description is required")
        @Size(max = 255, message = "Description must be at most 255 characters")
        String description,

        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
        BigDecimal amount,

        @NotNull(message = "paidByUserId is required")
        Long paidByUserId,

        @Size(max = 50, message = "Category must be at most 50 characters")
        String category,

        @NotNull(message = "splitType is required")
        SplitType splitType,

        @NotEmpty(message = "At least one participant is required")
        @Valid
        List<ExpenseParticipantRequest> participants,

        @Size(min = 3, max = 3, message = "Currency must be a 3-letter ISO 4217 code")
        String currency,

        @DecimalMin(value = "0.000001", message = "Exchange rate must be greater than zero")
        BigDecimal exchangeRate
) {
}
