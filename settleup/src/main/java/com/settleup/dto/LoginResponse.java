package com.settleup.dto;

public record LoginResponse(
        String token,
        String tokenType,
        long expiresIn
) {}