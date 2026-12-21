package com.settleup.dto;

public record UserResponse(
        Long id,
        String name,
        String email
) {
}