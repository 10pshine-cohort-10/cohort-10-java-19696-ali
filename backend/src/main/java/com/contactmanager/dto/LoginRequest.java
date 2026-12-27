package com.contactmanager.dto;

import jakarta.validation.constraints.NotBlank;

/** {@code identifier} is the email address or phone number used at registration. */
public record LoginRequest(
        @NotBlank(message = "Email or phone number is required") String identifier,
        @NotBlank(message = "Password is required") String password) {
}
