package com.settleup.dto;

import java.math.BigDecimal;

public record PersonalGroupBalanceResponse(
        Long groupId,
        String groupName,
        BigDecimal totalPaid,
        BigDecimal totalShare,
        BigDecimal settlementsPaid,
        BigDecimal settlementsReceived,
        BigDecimal netBalance,
        BalanceStatus status
) {
}
