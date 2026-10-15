package br.com.cliniccare.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

/**
 * Registra o histórico de consentimento LGPD com evidência mínima:
 * origem, IP da conexão, ator que registrou e hash do texto aceito (colunas da V21).
 */
@Service
public class ConsentService {
    private final JdbcTemplate jdbc;

    public ConsentService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void record(UUID tenant, UUID patient, String type, String version, boolean accepted) {
        record(tenant, patient, type, version, accepted, "SYSTEM", null, null);
    }

    public void record(UUID tenant, UUID patient, String type, String version, boolean accepted,
                       String source, UUID recordedBy, String textHash) {
        // As colunas accepted_at/revoked_at são TIMESTAMPTZ. O driver PostgreSQL
        // não consegue inferir java.time.Instant em PreparedStatement.setObject;
        // OffsetDateTime é suportado diretamente para TIMESTAMP WITH TIME ZONE.
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        jdbc.update(
            "INSERT INTO consents(tenant_id,patient_id,consent_type,version,accepted,accepted_at,revoked_at,ip_address,source,recorded_by,text_hash)"
                + " VALUES (?,?,?,?,?,?,?,?,?,?,?)",
            tenant,
            patient,
            type,
            version,
            accepted,
            accepted ? now : null,
            accepted ? null : now,
            AuditService.sanitizeIp(AuditService.currentIp()),
            source == null || source.isBlank() ? "SYSTEM" : source.trim(),
            recordedBy,
            textHash
        );
    }
}
