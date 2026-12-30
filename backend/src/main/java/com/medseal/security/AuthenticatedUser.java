package com.medseal.security;

public record AuthenticatedUser(
        Long id,
        String email,
        Role role,
        String organization
) {
}
