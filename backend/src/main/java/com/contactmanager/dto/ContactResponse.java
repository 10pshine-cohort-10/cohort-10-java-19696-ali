package com.contactmanager.dto;

import java.time.Instant;
import java.util.List;

public record ContactResponse(Long id, String firstName, String lastName, String title,
                              List<EmailDto> emails, List<PhoneDto> phones,
                              Instant createdAt, Instant updatedAt) {
}
