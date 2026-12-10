package br.com.cliniccare.security;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtInstanceIsolationTest {
    private static final String SECRET = "cliniccare-test-secret-at-least-32-bytes-long";

    @Test
    void accessTokenRemainsValidAcrossApiRestartWhenSigningSecretIsUnchanged() {
        JwtService firstInstance = new JwtService(SECRET, 20);
        AuthPrincipal principal = new AuthPrincipal(
            java.util.UUID.randomUUID(), java.util.UUID.randomUUID(),
            "terapeuta@cliniccare.demo", "THERAPIST", "Terapeuta de teste", null
        );

        String token = firstInstance.generateAccessToken(principal);
        Claims claims = firstInstance.parse(token);

        JwtService restartedInstance = new JwtService(SECRET, 20);
        assertTrue(firstInstance.belongsToCurrentInstance(claims));
        assertTrue(restartedInstance.belongsToCurrentInstance(claims));
        assertEquals(principal.userId(), restartedInstance.principal(claims).userId());
    }
}
