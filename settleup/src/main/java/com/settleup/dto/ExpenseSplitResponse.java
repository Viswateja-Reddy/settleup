package com.settleup.dto;

import java.math.BigDecimal;

public record ExpenseSplitResponse(
        Long userId,
        String userName,
        String userEmail,
        BigDecimal shareAmount,
        BigDecimal percentage
) {
}
