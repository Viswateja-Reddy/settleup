package com.settleup.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SettlementRequest(
        @NotNull(message = "paidToUserId is required")
        Long paidToUserId,

        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
        BigDecimal amount,

        @Size(max = 255, message = "Note must be at most 255 characters")
        String note,

        @Size(max = 100, message = "Idempotency key must be at most 100 characters")
        String idempotencyKey
) {
}
