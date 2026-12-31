package com.contactmanager.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Body used to create or update a contact. */
public record ContactRequest(
        @NotBlank(message = "First name is required")
        @Size(max = 100, message = "First name must be at most 100 characters")
        String firstName,

        @NotBlank(message = "Last name is required")
        @Size(max = 100, message = "Last name must be at most 100 characters")
        String lastName,

        @Size(max = 150, message = "Title must be at most 150 characters")
        String title,

        @Size(max = 10, message = "A contact can have at most 10 email addresses")
        List<@NotNull(message = "Email entry must not be null") @Valid EmailDto> emails,

        @Size(max = 10, message = "A contact can have at most 10 phone numbers")
        List<@NotNull(message = "Phone entry must not be null") @Valid PhoneDto> phones) {
}
