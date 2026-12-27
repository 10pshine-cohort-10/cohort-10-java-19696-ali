package com.contactmanager.dto;

import com.contactmanager.entity.PhoneLabel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record PhoneDto(
        @NotNull(message = "Phone label is required") PhoneLabel label,

        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = ValidationPatterns.CONTACT_PHONE, message = "Phone number is not valid")
        String number) {
}
