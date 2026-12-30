package com.medseal.user.dto;

import com.medseal.security.Role;
import com.medseal.user.User;

import java.time.Instant;

public record UserResponse(
        Long id,
        String email,
        String fullName,
        String organization,
        Role role,
        Instant createdAt
) {
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getOrganization(),
                user.getRole(),
                user.getCreatedAt()
        );
    }
}
