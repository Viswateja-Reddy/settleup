package com.settleup.dto;

import java.math.BigDecimal;
import java.util.List;

public record GroupBalancesResponse(
        Long groupId,
        String groupName,
        BigDecimal totalGroupExpenses,
        List<MemberBalanceResponse> balances
) {
}
