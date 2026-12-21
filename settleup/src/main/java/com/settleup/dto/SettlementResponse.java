package com.settleup.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.settleup.entity.SettlementStatus;

public record SettlementResponse(
        Long id,
        Long groupId,
        Long paidByUserId,
        String paidByUserName,
        Long paidToUserId,
        String paidToUserName,
        BigDecimal amount,
        SettlementStatus status,
        String note,
        Instant createdAt
) {
}
