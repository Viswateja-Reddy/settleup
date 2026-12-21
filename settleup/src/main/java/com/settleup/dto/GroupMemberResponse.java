package com.settleup.dto;

import java.time.Instant;
import com.settleup.entity.GroupRole;

public record GroupMemberResponse(
        Long userId,
        String name,
        String email,
        GroupRole role,
        Instant joinedAt
) {}