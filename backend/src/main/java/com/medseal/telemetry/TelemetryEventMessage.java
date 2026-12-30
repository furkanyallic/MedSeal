package com.medseal.telemetry;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Asynchronous event contract published by Core REST API and consumed by Audit Workers.
 */
public record TelemetryEventMessage(
        Long shipmentId,
        String deviceId,
        Long deviceSeq,
        BigDecimal temperature,
        BigDecimal humidity,
        Double latitude,
        Double longitude,
        Instant recordedAt
) {
}
