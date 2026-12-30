package com.medseal.shipment.dto;

import com.medseal.shipment.Shipment;
import com.medseal.shipment.ShipmentStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record ShipmentResponse(
        Long id,
        String shipmentCode,
        String cargoDescription,
        String origin,
        String destination,
        Long producerId,
        String producerOrganization,
        Long carrierId,
        String carrierOrganization,
        Long slaProfileId,
        String slaProfileName,
        BigDecimal slaMinTemp,
        BigDecimal slaMaxTemp,
        Integer slaMaxExcursionMinutes,
        String assignedDeviceId,
        ShipmentStatus status,
        boolean compromised,
        Integer excursionMinutes,
        Long lastChainIndex,
        String lastHash,
        String sealHash,
        Long sealedRecordCount,
        Instant startedAt,
        Instant deliveredAt,
        Instant sealedAt,
        Instant createdAt
) {
    public static ShipmentResponse from(Shipment s) {
        return new ShipmentResponse(
                s.getId(),
                s.getShipmentCode(),
                s.getCargoDescription(),
                s.getOrigin(),
                s.getDestination(),
                s.getProducer().getId(),
                s.getProducer().getOrganization(),
                s.getCarrier().getId(),
                s.getCarrier().getOrganization(),
                s.getSlaProfile().getId(),
                s.getSlaProfile().getName(),
                s.getSlaProfile().getMinTemp(),
                s.getSlaProfile().getMaxTemp(),
                s.getSlaProfile().getMaxExcursionMinutes(),
                s.getAssignedDeviceId(),
                s.getStatus(),
                s.isCompromised(),
                s.getExcursionMinutes(),
                s.getLastChainIndex(),
                s.getLastHash(),
                s.getSealHash(),
                s.getSealedRecordCount(),
                s.getStartedAt(),
                s.getDeliveredAt(),
                s.getSealedAt(),
                s.getCreatedAt()
        );
    }
}
