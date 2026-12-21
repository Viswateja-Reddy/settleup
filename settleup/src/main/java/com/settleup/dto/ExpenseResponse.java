package com.settleup.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.settleup.entity.SplitType;

public record ExpenseResponse(
        Long id,
        Long groupId,
        String description,
        BigDecimal amount,
        Long paidByUserId,
        String paidByUserName,
        Long createdByUserId,
        String createdByUserName,
        String category,
        SplitType splitType,
        String currency,
        BigDecimal originalAmount,
        BigDecimal exchangeRate,
        List<ExpenseSplitResponse> splits,
        Instant createdAt,
        Instant updatedAt
) {
}
