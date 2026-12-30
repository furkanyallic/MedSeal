package com.medseal.user;

import com.medseal.security.AuthenticatedUser;
import com.medseal.user.dto.AuthResponse;
import com.medseal.user.dto.LoginRequest;
import com.medseal.user.dto.RegisterRequest;
import com.medseal.user.dto.UserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@Profile("api")
@RequiredArgsConstructor
@Tag(name = "1. Authentication & Role Onboarding")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Endpoint #1: Register PRODUCER/LOGISTICS publicly, or AUDITOR/ADMIN with ADMIN token")
    public UserResponse register(@Valid @RequestBody RegisterRequest request,
                                 @AuthenticationPrincipal AuthenticatedUser caller) {
        return authService.register(request, caller);
    }

    @PostMapping("/login")
    @Operation(summary = "Endpoint #2: Authenticate with email/password and obtain stateless JWT access token")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }
}
