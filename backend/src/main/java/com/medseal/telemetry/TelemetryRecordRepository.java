package com.medseal.telemetry;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TelemetryRecordRepository extends JpaRepository<TelemetryRecord, Long> {

    boolean existsByShipmentIdAndDeviceSeq(Long shipmentId, Long deviceSeq);

    List<TelemetryRecord> findByShipmentIdOrderByChainIndexAsc(Long shipmentId);

    List<TelemetryRecord> findByShipmentIdOrderByRecordedAtAsc(Long shipmentId);

    Page<TelemetryRecord> findByShipmentIdOrderByChainIndexDesc(Long shipmentId, Pageable pageable);
}
