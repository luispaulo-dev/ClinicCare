package br.com.cliniccare.security;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class JwtAuthVersionTest {
    @Test
    void tokenCarregaAuthVersionEPwdAtEmMilissegundos() {
        JwtService jwt = new JwtService("segredo-de-teste-com-mais-de-32-bytes!!", 20);
        AuthPrincipal principal = new AuthPrincipal(UUID.randomUUID(), UUID.randomUUID(),
            "dono@clinica.example", "CLINIC_OWNER", "Dono", null);
        Instant changed = Instant.parse("2026-12-16T03:00:00.123Z");
        String token = jwt.generateAccessToken(principal, changed, 7L);
        var claims = jwt.parse(token);
        assertEquals(7L, claims.get("av", Number.class).longValue());
        assertEquals(changed.toEpochMilli(), claims.get("pwd_at", Number.class).longValue());
    }
}
