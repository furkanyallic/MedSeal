package com.medseal.shipment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateShipmentRequest(
        @NotBlank @Size(max = 64)
        @Schema(example = "SHP-2026-001")
        String shipmentCode,

        @NotBlank @Size(max = 255)
        @Schema(example = "mRNA Vaccine Batch #BNT-402 (5,000 Vials)")
        String cargoDescription,

        @NotBlank @Size(max = 160)
        @Schema(example = "Ankara GMP Production Facility")
        String origin,

        @NotBlank @Size(max = 160)
        @Schema(example = "Istanbul City Hospital Cold Storage")
        String destination,

        @NotNull
        @Schema(example = "2", description = "User ID of an account with LOGISTICS role")
        Long carrierId,

        @NotNull
        @Schema(example = "1", description = "ID of governing temperature SLA profile")
        Long slaProfileId,

        @NotBlank @Size(max = 80)
        @Schema(example = "TRUCK-IOT-01")
        String assignedDeviceId
) {
}
