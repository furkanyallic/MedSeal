package com.medseal.shipment;

import com.medseal.analytics.MktCalculator;
import com.medseal.security.AuthenticatedUser;
import com.medseal.security.Role;
import com.medseal.shipment.dto.CreateShipmentRequest;
import com.medseal.shipment.dto.ShipmentDetailResponse;
import com.medseal.shipment.dto.ShipmentResponse;
import com.medseal.shipment.dto.UpdateShipmentStatusRequest;
import com.medseal.sla.SlaProfile;
import com.medseal.sla.SlaProfileRepository;
import com.medseal.user.User;
import com.medseal.user.UserRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ShipmentService {

    public static final String LIVE_REDIS_KEY_PREFIX = "shipment:live:";

    private final ShipmentRepository shipmentRepository;
    private final UserRepository userRepository;
    private final SlaProfileRepository slaProfileRepository;
    private final StringRedisTemplate redisTemplate;
    private final MktCalculator mktCalculator;

    @Transactional
    public ShipmentResponse createShipment(CreateShipmentRequest req, AuthenticatedUser currentUser) {
        String code = req.shipmentCode().trim();
        if (shipmentRepository.existsByShipmentCodeIgnoreCase(code)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Shipment code already exists: " + code);
        }

        User producer = userRepository.findById(currentUser.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Producer user not found"));

        User carrier = userRepository.findById(req.carrierId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Carrier user not found: " + req.carrierId()));

        if (carrier.getRole() != Role.LOGISTICS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Assigned carrierId must belong to a user with LOGISTICS role");
        }

        SlaProfile sla = slaProfileRepository.findById(req.slaProfileId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "SLA profile not found: " + req.slaProfileId()));

        Shipment shipment = Shipment.builder()
                .shipmentCode(code)
                .cargoDescription(req.cargoDescription().trim())
                .origin(req.origin().trim())
                .destination(req.destination().trim())
                .producer(producer)
                .carrier(carrier)
                .slaProfile(sla)
                .assignedDeviceId(req.assignedDeviceId().trim())
                .status(ShipmentStatus.CREATED)
                .compromised(false)
                .excursionMinutes(0)
                .lastChainIndex(0L)
                .lastHash("GENESIS")
                .build();

        return ShipmentResponse.from(shipmentRepository.save(shipment));
    }

    @Transactional(readOnly = true)
    public Page<ShipmentResponse> listShipments(ShipmentStatus status,
                                                Boolean compromised,
                                                Pageable pageable,
                                                AuthenticatedUser currentUser) {
        Specification<Shipment> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // D6 Design Refinement: Centralized tenant data scoping
            if (currentUser.role() == Role.PRODUCER) {
                predicates.add(cb.equal(root.get("producer").get("id"), currentUser.id()));
            } else if (currentUser.role() == Role.LOGISTICS) {
                predicates.add(cb.equal(root.get("carrier").get("id"), currentUser.id()));
            }

            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (compromised != null) {
                predicates.add(cb.equal(root.get("compromised"), compromised));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return shipmentRepository.findAll(spec, pageable).map(ShipmentResponse::from);
    }

    @Transactional(readOnly = true)
    public ShipmentDetailResponse getShipmentDetail(Long id, AuthenticatedUser currentUser) {
        Shipment shipment = shipmentRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Shipment not found"));

        enforceAccessScope(shipment, currentUser);

        ShipmentDetailResponse.LiveTelemetrySummary liveSummary = readLiveSummaryFromRedis(shipment.getId());
        return new ShipmentDetailResponse(ShipmentResponse.from(shipment), liveSummary);
    }

    @Transactional
    public ShipmentResponse updateStatus(Long id,
                                         UpdateShipmentStatusRequest req,
                                         AuthenticatedUser currentUser) {
        // Acquire pessimistic lock so sealing and worker hash-chain writes serialize cleanly
        Shipment shipment = shipmentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Shipment not found"));

        enforceAccessScope(shipment, currentUser);

        ShipmentStatus current = shipment.getStatus();
        ShipmentStatus target = req.status();

        // D4 Design Refinement: Strict lifecycle state machine (invalid jumps return 409 Conflict)
        if (!current.canTransitionTo(target)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Invalid shipment state transition from " + current + " to " + target
            );
        }

        Instant now = Instant.now();
        shipment.setStatus(target);

        switch (target) {
            case IN_TRANSIT -> shipment.setStartedAt(now);
            case DELIVERED -> shipment.setDeliveredAt(now);
            case SEALED -> {
                // D1 Design Refinement: Anchor final chain head and total record count to detect tail truncation
                shipment.setSealedAt(now);
                shipment.setSealHash(shipment.getLastHash());
                shipment.setSealedRecordCount(shipment.getLastChainIndex());
            }
            default -> {
            }
        }

        return ShipmentResponse.from(shipmentRepository.save(shipment));
    }

    public void enforceAccessScope(Shipment shipment, AuthenticatedUser currentUser) {
        // D6: Return 404 Not Found on unauthorized cross-tenant lookup so shipment existence is not leaked
        if (currentUser.role() == Role.PRODUCER && !shipment.getProducer().getId().equals(currentUser.id())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Shipment not found");
        }
        if (currentUser.role() == Role.LOGISTICS && !shipment.getCarrier().getId().equals(currentUser.id())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Shipment not found");
        }
    }

    private ShipmentDetailResponse.LiveTelemetrySummary readLiveSummaryFromRedis(Long shipmentId) {
        try {
            Map<Object, Object> raw = redisTemplate.opsForHash().entries(LIVE_REDIS_KEY_PREFIX + shipmentId);
            if (raw == null || raw.isEmpty()) {
                return null;
            }
            Double lastTemp = parseDouble(raw.get("lastTemp"));
            Double lastHum = parseDouble(raw.get("lastHumidity"));
            String lastDevice = raw.get("lastDeviceId") != null ? raw.get("lastDeviceId").toString() : null;
            String lastTs = raw.get("lastRecordedAt") != null ? raw.get("lastRecordedAt").toString() : null;
            Long count = parseLong(raw.get("sampleCount"));
            Double boltzmannSum = parseDouble(raw.get("boltzmannSum"));

            Double liveMkt = null;
            if (count != null && count > 0 && boltzmannSum != null && boltzmannSum > 0.0) {
                liveMkt = mktCalculator.calculateFromBoltzmannSum(boltzmannSum, count);
            }

            return new ShipmentDetailResponse.LiveTelemetrySummary(
                    lastTemp, lastHum, lastDevice, lastTs, count, liveMkt
            );
        } catch (Exception ignored) {
            return null;
        }
    }

    private Double parseDouble(Object val) {
        return val == null ? null : Double.parseDouble(val.toString());
    }

    private Long parseLong(Object val) {
        return val == null ? null : Long.parseLong(val.toString());
    }
}
