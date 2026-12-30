package com.medseal.alert;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AlertRepository extends JpaRepository<Alert, Long> {
    List<Alert> findByShipmentIdOrderByCreatedAtDesc(Long shipmentId);
}
