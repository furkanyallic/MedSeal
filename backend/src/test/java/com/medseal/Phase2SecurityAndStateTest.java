package com.medseal;

import com.medseal.security.AuthenticatedUser;
import com.medseal.security.JwtService;
import com.medseal.security.Role;
import com.medseal.shipment.ShipmentStatus;
import com.medseal.user.User;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Phase2SecurityAndStateTest {

    @Test
    void jwtServiceGeneratesAndParsesRoleAndTenantClaims() {
        JwtService jwtService = new JwtService(
                "TestJwtSecretKeyWithMoreThan32BytesForHmacSha256Verification!",
                60
        );
        User user = User.builder()
                .id(42L)
                .email("producer@medseal.io")
                .fullName("Test Producer")
                .organization("BioNTech Lab")
                .role(Role.PRODUCER)
                .passwordHash("hashed")
                .build();

        String token = jwtService.generateToken(user);
        AuthenticatedUser parsed = jwtService.parseToken(token);

        assertEquals(42L, parsed.id());
        assertEquals("producer@medseal.io", parsed.email());
        assertEquals(Role.PRODUCER, parsed.role());
        assertEquals("BioNTech Lab", parsed.organization());
    }

    @Test
    void shipmentStateMachineEnforcesStrictForwardProgression() {
        assertTrue(ShipmentStatus.CREATED.canTransitionTo(ShipmentStatus.IN_TRANSIT));
        assertTrue(ShipmentStatus.IN_TRANSIT.canTransitionTo(ShipmentStatus.DELIVERED));
        assertTrue(ShipmentStatus.DELIVERED.canTransitionTo(ShipmentStatus.SEALED));

        // Invalid jumps (must trigger 409 Conflict in ShipmentService)
        assertFalse(ShipmentStatus.CREATED.canTransitionTo(ShipmentStatus.SEALED));
        assertFalse(ShipmentStatus.CREATED.canTransitionTo(ShipmentStatus.DELIVERED));
        assertFalse(ShipmentStatus.SEALED.canTransitionTo(ShipmentStatus.IN_TRANSIT));
        assertFalse(ShipmentStatus.SEALED.canTransitionTo(ShipmentStatus.SEALED));
    }
}
