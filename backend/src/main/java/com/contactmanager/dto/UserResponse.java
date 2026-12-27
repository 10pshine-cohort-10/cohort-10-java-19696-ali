package com.contactmanager.dto;

import com.contactmanager.entity.User;
import java.time.Instant;

public record UserResponse(Long id, String firstName, String lastName, String email, String phone,
                           Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getFirstName(), user.getLastName(), user.getEmail(),
                user.getPhone(), user.getCreatedAt());
    }
}
