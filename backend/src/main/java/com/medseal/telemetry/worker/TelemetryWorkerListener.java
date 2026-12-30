package com.medseal.telemetry.worker;

import com.medseal.telemetry.TelemetryEventMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Active ONLY in containers running with SPRING_PROFILES_ACTIVE=worker.
 * Phase 3 will wire pessimistic shipment lock, chainIndex assignment,
 * HMAC-SHA256 sealing, excursion detection, and Redis live summary refresh here.
 */
@Slf4j
@Component
@Profile("worker")
public class TelemetryWorkerListener {

    @RabbitListener(queues = "${medseal.messaging.queue}")
    public void handleTelemetryEvent(TelemetryEventMessage event) {
        log.info("[AuditWorker] Consumed telemetry packet shipmentId={} deviceId={} seq={} temp={}",
                event.shipmentId(), event.deviceId(), event.deviceSeq(), event.temperature());
    }
}
