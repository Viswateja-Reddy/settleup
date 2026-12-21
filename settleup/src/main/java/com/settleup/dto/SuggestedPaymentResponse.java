package com.settleup.dto;

import java.math.BigDecimal;

public record SuggestedPaymentResponse(
        Long fromUserId,
        String fromUserName,
        Long toUserId,
        String toUserName,
        BigDecimal amount
) {
}
