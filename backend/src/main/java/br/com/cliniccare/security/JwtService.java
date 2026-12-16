package br.com.cliniccare.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;

@Service
public class JwtService {
    private final SecretKey key;
    private final long accessMinutes;
    private final String instanceId = UUID.randomUUID().toString();
    public JwtService(@Value("${app.jwt.secret}") String secret, @Value("${app.jwt.access-token-minutes}") long accessMinutes) {
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) throw new IllegalArgumentException("JWT_SECRET precisa ter ao menos 32 bytes.");
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)); this.accessMinutes = accessMinutes;
    }
    public String generateAccessToken(AuthPrincipal principal) {
        return generateAccessToken(principal, null);
    }
    public String generateAccessToken(AuthPrincipal principal, Instant passwordChangedAt) {
        return generateAccessToken(principal, passwordChangedAt, 0L);
    }
    public String generateAccessToken(AuthPrincipal principal, Instant passwordChangedAt, long authVersion) {
        Instant now=Instant.now();
        return Jwts.builder().subject(principal.email()).claim("uid", principal.userId().toString())
            .claim("pwd_at", passwordChangedAt == null ? 0L : passwordChangedAt.toEpochMilli())
            .claim("av", authVersion)
            .claim("tid", principal.tenantId()==null?null:principal.tenantId().toString()).claim("role", principal.role())
            .claim("name", principal.fullName()).claim("pid", principal.patientId()==null?null:principal.patientId().toString())
            .issuedAt(Date.from(now)).expiration(Date.from(now.plusSeconds(accessMinutes*60))).signWith(key).compact();
    }
    public Claims parse(String token) { return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload(); }
    public boolean belongsToCurrentInstance(Claims claims) { return true; }
    public String instanceId() { return instanceId; }
    public AuthPrincipal principal(Claims claims) {
        return new AuthPrincipal(UUID.fromString(claims.get("uid",String.class)), parseUuid(claims.get("tid",String.class)), claims.getSubject(),
            claims.get("role",String.class), claims.get("name",String.class), parseUuid(claims.get("pid",String.class)));
    }
    private UUID parseUuid(String value){ return value==null?null:UUID.fromString(value); }
}
