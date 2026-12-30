package com.medseal.user;

import com.medseal.security.AuthenticatedUser;
import com.medseal.user.dto.UserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@Profile("api")
@RequiredArgsConstructor
@Tag(name = "1. Authentication & Role Onboarding")
public class UserController {

    private final AuthService authService;

    @GetMapping("/me")
    @Operation(summary = "Endpoint #3: Inspect authenticated user's identity, organization, and RBAC role")
    public UserResponse getMe(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return authService.getCurrentUser(currentUser);
    }
}
