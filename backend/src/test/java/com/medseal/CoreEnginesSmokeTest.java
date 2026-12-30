package com.medseal;

import com.medseal.analytics.MktCalculator;
import com.medseal.ledger.HmacChainService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CoreEnginesSmokeTest {

    @Test
    void mktOfConstantTemperatureEqualsSameTemperature() {
        MktCalculator calc = new MktCalculator();
        double mkt = calc.calculateCelsius(List.of(5.0, 5.0, 5.0, 5.0));
        assertEquals(5.0, mkt, 0.05);
    }

    @Test
    void mktWeightsThermalSpikesHigherThanArithmeticMean() {
        MktCalculator calc = new MktCalculator();
        List<Double> temps = List.of(4.0, 4.0, 4.0, 20.0);
        double arithmeticMean = 8.0;
        double mkt = calc.calculateCelsius(temps);
        assertTrue(mkt > arithmeticMean, "Arrhenius MKT must exceed simple mean under thermal spikes");
    }

    @Test
    void hmacChainProducesDeterministicHashAndDetectsTampering() {
        HmacChainService hmac = new HmacChainService("test-secret-ledger-key");
        Instant ts = Instant.parse("2026-12-30T14:00:00Z");

        String h1 = hmac.computeRecordHash(1L, 1L, "TRUCK-01", 1L,
                new BigDecimal("4.50"), new BigDecimal("50.0"), ts, HmacChainService.GENESIS_HASH);
        String h1SameScale = hmac.computeRecordHash(1L, 1L, "TRUCK-01", 1L,
                new BigDecimal("4.5"), new BigDecimal("50.00"), ts, HmacChainService.GENESIS_HASH);
        String h1Tampered = hmac.computeRecordHash(1L, 1L, "TRUCK-01", 1L,
                new BigDecimal("14.50"), new BigDecimal("50.0"), ts, HmacChainService.GENESIS_HASH);

        assertEquals(h1, h1SameScale, "BigDecimal scale differences (4.5 vs 4.50) must produce identical hash");
        assertNotEquals(h1, h1Tampered, "Temperature alteration must immediately change HMAC digest");
    }
}
