package com.settleup.dto;

import java.time.Instant;

public record GroupResponse(
        Long id,
        String name,
        String description,
        Long createdBy,
        Instant createdAt
) {}