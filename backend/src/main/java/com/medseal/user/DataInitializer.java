package com.medseal.user;

import com.medseal.security.Role;
import com.medseal.sla.SlaProfile;
import com.medseal.sla.SlaProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Locale;

/**
 * Replica-safe startup initializer (D5):
 * Ensures the initial ADMIN user and a baseline WHO Vaccine SLA profile exist
 * even when multiple stateless API replicas boot simultaneously.
 */
@Slf4j
@Component
@Profile("api")
@RequiredArgsConstructor
public class DataInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final SlaProfileRepository slaProfileRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${medseal.security.admin-seed-email}")
    private String adminEmail;

    @Value("${medseal.security.admin-seed-password}")
    private String adminPassword;

    @Override
    public void run(ApplicationArguments args) {
        User admin = ensureSeedAdmin();
        ensureDefaultSlaProfile(admin.getId());
    }

    private User ensureSeedAdmin() {
        String email = adminEmail.trim().toLowerCase(Locale.ROOT);
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            try {
                User saved = userRepository.save(User.builder()
                        .email(email)
                        .passwordHash(passwordEncoder.encode(adminPassword))
                        .fullName("MedSeal Platform Admin")
                        .organization("MedSeal Governance Authority")
                        .role(Role.ADMIN)
                        .build());
                log.info("[Bootstrap] Seeded initial ADMIN account: {}", email);
                return saved;
            } catch (DataIntegrityViolationException ex) {
                // Another API replica won the race; fetch the committed user
                return userRepository.findByEmailIgnoreCase(email).orElseThrow();
            }
        });
    }

    private void ensureDefaultSlaProfile(Long creatorId) {
        if (slaProfileRepository.count() == 0) {
            try {
                slaProfileRepository.save(SlaProfile.builder()
                        .name("WHO Standard Vaccine Cold-Chain (2-8°C)")
                        .minTemp(new BigDecimal("2.00"))
                        .maxTemp(new BigDecimal("8.00"))
                        .maxExcursionMinutes(15)
                        .createdBy(creatorId)
                        .build());
                log.info("[Bootstrap] Seeded default WHO Vaccine SLA Profile (2.00°C - 8.00°C, max 15m)");
            } catch (Exception ex) {
                log.debug("[Bootstrap] Default SLA profile already initialized by peer replica");
            }
        }
    }
}
