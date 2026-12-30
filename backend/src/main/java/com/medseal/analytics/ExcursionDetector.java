package com.medseal.analytics;

import com.medseal.alert.Alert;
import com.medseal.sla.SlaProfile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Evaluates incoming telemetry against a shipment's SLA thermal bounds.
 * - CRITICAL: strictly below minTemp or strictly above maxTemp
 * - WARNING:  within 0.5 °C safety margin of minTemp or maxTemp
 */
@Component
public class ExcursionDetector {

    private static final BigDecimal WARNING_MARGIN = new BigDecimal("0.50");

    public Optional<Alert.Severity> evaluate(BigDecimal temperature, SlaProfile sla) {
        if (temperature.compareTo(sla.getMinTemp()) < 0 || temperature.compareTo(sla.getMaxTemp()) > 0) {
            return Optional.of(Alert.Severity.CRITICAL);
        }
        BigDecimal lowWarnBound = sla.getMinTemp().add(WARNING_MARGIN);
        BigDecimal highWarnBound = sla.getMaxTemp().subtract(WARNING_MARGIN);
        if (lowWarnBound.compareTo(highWarnBound) < 0 &&
                (temperature.compareTo(lowWarnBound) <= 0 || temperature.compareTo(highWarnBound) >= 0)) {
            return Optional.of(Alert.Severity.WARNING);
        }
        return Optional.empty();
    }
}
