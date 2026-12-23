package com.contactmanager.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.AssertTrue;
import java.nio.charset.StandardCharsets;
import com.contactmanager.util.Identifiers;

/** Self-registration. Either {@code email} or {@code phone} must be supplied (checked in AuthService). */
public record RegisterRequest(
        @NotBlank(message = "First name is required")
        @Size(max = 100, message = "First name must be at most 100 characters")
        String firstName,

        @NotBlank(message = "Last name is required")
        @Size(max = 100, message = "Last name must be at most 100 characters")
        String lastName,

        @Email(message = "Email address is not valid")
        @Size(max = 254, message = "Email address must be at most 254 characters")
        String email,

        @Pattern(regexp = ValidationPatterns.OPTIONAL_PHONE, message = "Phone number is not valid")
        String phone,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
        @Pattern(regexp = ValidationPatterns.PASSWORD,
                message = "Password must contain at least one letter and one number")
        String password) {

    @AssertTrue(message = "Phone number is not valid")
    public boolean isPhoneValid() {
        if (phone == null || phone.isBlank()) {
            return true;
        }
        String normalized = Identifiers.normalizePhone(phone);
        if (normalized == null) {
            return false;
        }
        long digitCount = normalized.chars().filter(Character::isDigit).count();
        return digitCount >= 7 && normalized.length() <= 20;
    }

    @AssertTrue(message = "Password must be at most 72 UTF-8 bytes")
    public boolean isPasswordByteLengthValid() {
        return password == null
                || password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
