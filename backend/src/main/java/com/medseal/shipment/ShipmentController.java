package com.medseal.shipment;

import com.medseal.security.AuthenticatedUser;
import com.medseal.shipment.dto.CreateShipmentRequest;
import com.medseal.shipment.dto.ShipmentDetailResponse;
import com.medseal.shipment.dto.ShipmentResponse;
import com.medseal.shipment.dto.UpdateShipmentStatusRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/shipments")
@Profile("api")
@RequiredArgsConstructor
@Tag(name = "3. Cold-Chain Shipments & Lifecycle")
public class ShipmentController {

    private final ShipmentService shipmentService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('PRODUCER')")
    @Operation(summary = "Endpoint #6: Create a new cold-chain shipment bound to an SLA profile and carrier (PRODUCER)")
    public ShipmentResponse createShipment(@Valid @RequestBody CreateShipmentRequest request,
                                           @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return shipmentService.createShipment(request, currentUser);
    }

    @GetMapping
    @Operation(summary = "Endpoint #7: List shipments with tenant data scoping, optional status/compromised filter, and pagination")
    public Page<ShipmentResponse> listShipments(
            @RequestParam(required = false) ShipmentStatus status,
            @RequestParam(required = false) Boolean compromised,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        PageRequest pageable = PageRequest.of(Math.max(page, 0), safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        return shipmentService.listShipments(status, compromised, pageable, currentUser);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Endpoint #8: Get shipment details, ledger head, and live Redis telemetry/MKT summary")
    public ShipmentDetailResponse getShipment(@PathVariable Long id,
                                              @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return shipmentService.getShipmentDetail(id, currentUser);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('LOGISTICS', 'ADMIN')")
    @Operation(summary = "Endpoint #9: Advance shipment lifecycle (CREATED -> IN_TRANSIT -> DELIVERED -> SEALED) and seal ledger")
    public ShipmentResponse updateStatus(@PathVariable Long id,
                                         @Valid @RequestBody UpdateShipmentStatusRequest request,
                                         @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return shipmentService.updateStatus(id, request, currentUser);
    }
}
