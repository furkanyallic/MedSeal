package com.medseal.shipment.dto;

public record ShipmentDetailResponse(
        ShipmentResponse shipment,
        LiveTelemetrySummary liveTelemetry
) {
    public record LiveTelemetrySummary(
            Double lastTemperatureCelsius,
            Double lastHumidityPercent,
            String lastDeviceId,
            String lastRecordedAt,
            Long sampleCount,
            Double liveMktCelsius
    ) {
    }
}
