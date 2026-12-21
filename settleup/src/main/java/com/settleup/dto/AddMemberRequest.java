package com.settleup.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record AddMemberRequest(

        @NotBlank(message = "Email is required")
        @Email(message = "Enter a valid email address")
        String email

) {}