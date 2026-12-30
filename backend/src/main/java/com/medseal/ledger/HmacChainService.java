package com.medseal.ledger;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;

/**
 * D1 & D2 Design Refinement:
 * Keyed HMAC-SHA256 hash chain over canonical deterministic payload fields.
 * Because MEDSEAL_LEDGER_KEY lives outside PostgreSQL, even a privileged DBA
 * cannot recompute a valid chain after altering or deleting rows.
 */
@Service
public class HmacChainService {

    private static final String HMAC_ALGO = "HmacSHA256";
    public static final String GENESIS_HASH = "GENESIS";

    private final byte[] secretKeyBytes;

    public HmacChainService(@Value("${medseal.ledger.hmac-secret}") String secretKey) {
        this.secretKeyBytes = secretKey.getBytes(StandardCharsets.UTF_8);
    }

    public String computeRecordHash(Long shipmentId,
                                    Long chainIndex,
                                    String deviceId,
                                    Long deviceSeq,
                                    BigDecimal temperature,
                                    BigDecimal humidity,
                                    Instant recordedAt,
                                    String prevHash) {
        String canonicalPayload = String.join("|",
                String.valueOf(shipmentId),
                String.valueOf(chainIndex),
                deviceId,
                String.valueOf(deviceSeq),
                normalizeDecimal(temperature),
                normalizeDecimal(humidity),
                recordedAt.truncatedTo(ChronoUnit.MILLIS).toString(),
                prevHash
        );
        return hmacSha256Hex(canonicalPayload);
    }

    private String normalizeDecimal(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private String hmacSha256Hex(String payload) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGO);
            mac.init(new SecretKeySpec(secretKeyBytes, HMAC_ALGO));
            byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to compute HMAC-SHA256 ledger digest", e);
        }
    }
}
