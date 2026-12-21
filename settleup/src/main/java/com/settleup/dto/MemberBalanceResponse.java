package com.settleup.dto;

import java.math.BigDecimal;

public record MemberBalanceResponse(
        Long userId,
        String userName,
        String userEmail,
        BigDecimal totalPaid,
        BigDecimal totalShare,
        BigDecimal settlementsPaid,
        BigDecimal settlementsReceived,
        BigDecimal netBalance,
        BalanceStatus status
) {
}
