package com.medseal.user.dto;

import com.medseal.security.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Email
        @Schema(example = "producer@biontech-pharma.com")
        String email,

        @NotBlank @Size(min = 6, max = 100)
        @Schema(example = "Secret123!")
        String password,

        @NotBlank @Size(max = 120)
        @Schema(example = "Dr. Selin Kaya")
        String fullName,

        @NotBlank @Size(max = 160)
        @Schema(example = "BioNTech Pharma Manufacturing")
        String organization,

        @NotNull
        @Schema(example = "PRODUCER", description = "Public self-registration supports PRODUCER or LOGISTICS. AUDITOR and ADMIN require an ADMIN token.")
        Role role
) {
}
