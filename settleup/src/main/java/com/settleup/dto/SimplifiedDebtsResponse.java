package com.settleup.dto;

import java.util.List;

public record SimplifiedDebtsResponse(
        Long groupId,
        String groupName,
        List<SuggestedPaymentResponse> suggestedPayments
) {
}
