package com.medseal.sla;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "sla_profiles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SlaProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "min_temp", nullable = false, precision = 6, scale = 2)
    private BigDecimal minTemp;

    @Column(name = "max_temp", nullable = false, precision = 6, scale = 2)
    private BigDecimal maxTemp;

    @Column(name = "max_excursion_minutes", nullable = false)
    private Integer maxExcursionMinutes;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}
