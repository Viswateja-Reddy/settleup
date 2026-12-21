package com.settleup.dto;

import java.math.BigDecimal;
import java.util.List;

public record PersonalBalancesResponse(
        Long userId,
        BigDecimal totalNetBalance,
        BigDecimal totalOwed,
        BigDecimal totalReceivable,
        List<PersonalGroupBalanceResponse> groupBalances
) {
}
