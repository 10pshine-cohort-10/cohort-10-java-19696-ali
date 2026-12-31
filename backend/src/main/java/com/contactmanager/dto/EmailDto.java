package com.contactmanager.dto;

import com.contactmanager.entity.EmailLabel;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record EmailDto(
        @NotNull(message = "Email label is required") EmailLabel label,

        @NotBlank(message = "Email address is required")
        // The column is VARCHAR: anything outside ASCII would be stored as "?".
        @Email(regexp = "\\p{ASCII}*", message = "Email address is not valid")
        @Size(max = 254, message = "Email address must be at most 254 characters")
        String address) {
}
