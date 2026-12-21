package com.settleup.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record ExpenseParticipantRequest(
        @NotNull(message = "Participant userId is required")
        Long userId,

        @DecimalMin(value = "0.00", message = "Share amount cannot be negative")
        BigDecimal shareAmount,

        @DecimalMin(value = "0.00", message = "Percentage cannot be negative")
        BigDecimal percentage
) {
}
