package com.medseal.shipment;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ShipmentRepository extends JpaRepository<Shipment, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Shipment s JOIN FETCH s.slaProfile WHERE s.id = :id")
    Optional<Shipment> findByIdForUpdate(@Param("id") Long id);

    List<Shipment> findByProducerIdOrderByCreatedAtDesc(Long producerId);

    List<Shipment> findByCarrierIdOrderByCreatedAtDesc(Long carrierId);
}
