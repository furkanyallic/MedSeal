package com.medseal.shipment;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ShipmentRepository extends JpaRepository<Shipment, Long>, JpaSpecificationExecutor<Shipment> {

    boolean existsByShipmentCodeIgnoreCase(String shipmentCode);

    @Override
    @EntityGraph(attributePaths = {"producer", "carrier", "slaProfile"})
    Page<Shipment> findAll(Specification<Shipment> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"producer", "carrier", "slaProfile"})
    Optional<Shipment> findWithDetailsById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Shipment s JOIN FETCH s.producer JOIN FETCH s.carrier JOIN FETCH s.slaProfile WHERE s.id = :id")
    Optional<Shipment> findByIdForUpdate(@Param("id") Long id);
}
