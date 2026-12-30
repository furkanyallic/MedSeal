package com.medseal.shipment;

import com.medseal.sla.SlaProfile;
import com.medseal.user.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "shipments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Shipment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "shipment_code", nullable = false, unique = true, length = 64)
    private String shipmentCode;

    @Column(name = "cargo_description", nullable = false)
    private String cargoDescription;

    @Column(nullable = false, length = 160)
    private String origin;

    @Column(nullable = false, length = 160)
    private String destination;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producer_id", nullable = false)
    private User producer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "carrier_id", nullable = false)
    private User carrier;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "sla_profile_id", nullable = false)
    private SlaProfile slaProfile;

    @Column(name = "assigned_device_id", nullable = false, length = 80)
    private String assignedDeviceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    @Builder.Default
    private ShipmentStatus status = ShipmentStatus.CREATED;

    @Column(nullable = false)
    @Builder.Default
    private boolean compromised = false;

    @Column(name = "excursion_minutes", nullable = false)
    @Builder.Default
    private Integer excursionMinutes = 0;

    @Column(name = "last_chain_index", nullable = false)
    @Builder.Default
    private Long lastChainIndex = 0L;

    @Column(name = "last_hash", nullable = false, length = 64)
    @Builder.Default
    private String lastHash = "GENESIS";

    @Column(name = "seal_hash", length = 64)
    private String sealHash;

    @Column(name = "sealed_record_count")
    private Long sealedRecordCount;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "sealed_at")
    private Instant sealedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}
