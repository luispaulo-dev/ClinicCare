package br.com.cliniccare.service;

import br.com.cliniccare.domain.Appointment;
import br.com.cliniccare.security.AuthPrincipal;
import br.com.cliniccare.tenant.TenantAccess;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Restringe prontuários e pacientes do terapeuta aos vínculos clínicos da própria clínica. */
@Service
public class TherapistAccessService {
    private final JdbcTemplate jdbc;
    public TherapistAccessService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public Set<UUID> linkedPatientIds(UUID tenantId, UUID therapistId) {
        return jdbc.queryForList(
            "SELECT patient_id FROM patient_provider_links WHERE tenant_id=? AND user_id=?",
            UUID.class, tenantId, therapistId
        ).stream().collect(Collectors.toUnmodifiableSet());
    }

    public void requirePatient(UUID tenantId, UUID patientId) {
        AuthPrincipal principal = TenantAccess.principal();
        if (!"THERAPIST".equals(principal.role())) return;
        boolean linked = Boolean.TRUE.equals(jdbc.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM patient_provider_links WHERE tenant_id=? AND patient_id=? AND user_id=?)",
            Boolean.class, tenantId, patientId, principal.userId()
        ));
        if (!linked) throw new AccessDeniedException("Este paciente não está vinculado ao seu atendimento.");
    }

    public void requireAppointment(Appointment appointment) {
        AuthPrincipal principal = TenantAccess.principal();
        if (!Set.of("CLINIC_OWNER", "CLINIC_ADMIN", "RECEPTIONIST", "COORDINATOR").contains(principal.role())
                && !principal.userId().equals(appointment.getTherapistId())) {
            throw new AccessDeniedException("Você só pode visualizar seus próprios agendamentos.");
        }
    }
}
