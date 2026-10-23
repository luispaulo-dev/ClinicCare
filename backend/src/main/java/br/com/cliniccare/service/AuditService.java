package br.com.cliniccare.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Map;
import java.util.UUID;

/** Trilha de auditoria append-only (grants na V21 revogam UPDATE/DELETE do runtime). */
@Service
public class AuditService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public AuditService(JdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    public void log(UUID tenant, UUID actor, String action, String resource, UUID resourceId,
                    Map<String, Object> metadata) {
        log(tenant, actor, action, resource, resourceId, metadata, currentIp());
    }

    public void log(UUID tenant, UUID actor, String action, String resource, UUID resourceId,
                    Map<String, Object> metadata, String ipAddress) {
        try {
            jdbc.update(
                "INSERT INTO audit_events(tenant_id,actor_id,action,resource_type,resource_id,ip_address,metadata) VALUES (?,?,?,?,?,?,?::jsonb)",
                tenant, actor, action, resource, resourceId, sanitizeIp(ipAddress),
                mapper.writeValueAsString(metadata == null ? Map.of() : metadata));
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao registrar auditoria.", e);
        }
    }

    /** IP da conexão atual, sem confiar em headers forjáveis (X-Forwarded-For etc.). */
    public static String currentIp() {
        try {
            if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
                HttpServletRequest request = attrs.getRequest();
                return request == null ? null : request.getRemoteAddr();
            }
        } catch (Exception ignored) {
            // Fora de contexto HTTP (scheduler/testes): auditoria segue sem IP.
        }
        return null;
    }

    static String sanitizeIp(String ip) {
        if (ip == null || ip.isBlank()) return null;
        String value = ip.trim();
        return value.length() > 64 ? value.substring(0, 64) : value;
    }
}
