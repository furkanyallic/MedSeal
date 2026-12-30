package com.medseal.shipment.dto;

import com.medseal.shipment.ShipmentStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record UpdateShipmentStatusRequest(
        @NotNull
        @Schema(example = "IN_TRANSIT", description = "Allowed progression: CREATED -> IN_TRANSIT -> DELIVERED -> SEALED")
        ShipmentStatus status
) {
}
