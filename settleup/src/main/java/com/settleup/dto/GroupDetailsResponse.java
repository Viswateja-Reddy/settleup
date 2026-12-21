package com.settleup.dto;

import java.time.Instant;
import java.util.List;

public record GroupDetailsResponse(
        Long id,
        String name,
        String description,
        Long createdBy,
        Instant createdAt,
        List<GroupMemberResponse> members
) {}