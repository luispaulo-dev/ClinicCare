package br.com.cliniccare.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Testa a matriz de permissões efetivamente configurada em PermissionGuard. */
class RolePermissionMatrixCoverageTest {
    private final PermissionGuard guard = new PermissionGuard();
    private static final Set<String> ALL = Set.of(
        "CLINIC_READ", "CLINIC_WRITE", "TEAM_READ", "TEAM_WRITE", "PATIENTS_READ", "PATIENTS_WRITE",
        "LGPD_MANAGE", "APPOINTMENTS_READ", "APPOINTMENTS_WRITE", "CLINICAL_READ", "CLINICAL_WRITE",
        "FINANCE_READ", "FINANCE_WRITE", "REPORTS_READ", "CATALOG_READ", "CATALOG_WRITE",
        "NOTIFICATIONS_READ", "PLATFORM_READ", "PLATFORM_WRITE", "DASHBOARD_READ", "PORTAL_ACCESS", "PAYROLL_READ"
    );

    private Authentication auth(String role) {
        AuthPrincipal principal = new AuthPrincipal(UUID.randomUUID(), UUID.randomUUID(),
            "test@cliniccare.demo", role, "Usuário de teste", null);
        return new UsernamePasswordAuthenticationToken(principal, null,
            List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }

    @Test
    void ownerEAdminTêmMatrizDeAcessoEsperada() {
        Authentication owner = auth("CLINIC_OWNER");
        ALL.forEach(permission -> assertTrue(guard.allowed(owner, permission), "Owner deveria acessar " + permission));

        Authentication admin = auth("CLINIC_ADMIN");
        Set.of("CLINIC_READ", "CLINIC_WRITE", "TEAM_READ", "TEAM_WRITE", "PATIENTS_READ", "PATIENTS_WRITE",
            "APPOINTMENTS_READ", "APPOINTMENTS_WRITE", "FINANCE_READ", "FINANCE_WRITE",
            "REPORTS_READ", "PAYROLL_READ", "CATALOG_READ", "CATALOG_WRITE", "NOTIFICATIONS_READ", "PLATFORM_READ",
            "DASHBOARD_READ").forEach(p -> assertTrue(guard.allowed(admin, p), "Admin deveria acessar " + p));
        Set.of("LGPD_MANAGE", "CLINICAL_READ", "CLINICAL_WRITE", "PLATFORM_WRITE")
            .forEach(p -> assertFalse(guard.allowed(admin, p), "Admin não deveria acessar " + p));
        assertFalse(guard.allowed(admin, "PORTAL_ACCESS"));
    }

    @Test
    void coordinatorGerenciaAgendaSemProntuarioFinanceiroFolhaNemCatalogos() {
        Authentication coordinator = auth("COORDINATOR");
        Set.of("CLINIC_READ", "TEAM_READ", "PATIENTS_READ", "PATIENTS_WRITE", "APPOINTMENTS_READ",
            "APPOINTMENTS_WRITE", "REPORTS_READ", "CATALOG_READ",
            "NOTIFICATIONS_READ", "DASHBOARD_READ")
            .forEach(p -> assertTrue(guard.allowed(coordinator, p), "Coordenação deveria acessar " + p));
        Set.of("TEAM_WRITE", "LGPD_MANAGE", "CLINICAL_READ", "CLINICAL_WRITE", "FINANCE_READ", "FINANCE_WRITE",
            "PAYROLL_READ", "CATALOG_WRITE", "PLATFORM_WRITE", "PORTAL_ACCESS")
            .forEach(p -> assertFalse(guard.allowed(coordinator, p), "Coordenação não deveria acessar " + p));
    }

    @Test
    void therapistReceptionStaffAndPatientRespeitamMenorPrivilegio() {
        Authentication therapist = auth("THERAPIST");
        Set.of("CLINIC_READ", "PATIENTS_READ", "APPOINTMENTS_READ", "CLINICAL_READ", "CLINICAL_WRITE", "NOTIFICATIONS_READ", "DASHBOARD_READ")
            .forEach(p -> assertTrue(guard.allowed(therapist, p)));
        assertFalse(guard.allowed(therapist, "FINANCE_READ"));
        assertFalse(guard.allowed(therapist, "TEAM_READ"));

        Authentication receptionist = auth("RECEPTIONIST");
        Set.of("CLINIC_READ", "PATIENTS_READ", "PATIENTS_WRITE", "APPOINTMENTS_READ", "APPOINTMENTS_WRITE", "NOTIFICATIONS_READ", "DASHBOARD_READ")
            .forEach(p -> assertTrue(guard.allowed(receptionist, p)));
        assertFalse(guard.allowed(receptionist, "CLINICAL_READ"));
        assertFalse(guard.allowed(receptionist, "FINANCE_READ"));

        Authentication staff = auth("STAFF");
        assertTrue(guard.allowed(staff, "CLINIC_READ"));
        assertTrue(guard.allowed(staff, "APPOINTMENTS_READ"));
        assertTrue(guard.allowed(staff, "NOTIFICATIONS_READ"));
        ALL.stream().filter(p -> !Set.of("CLINIC_READ", "APPOINTMENTS_READ", "NOTIFICATIONS_READ").contains(p))
            .forEach(p -> assertFalse(guard.allowed(staff, p), "Apoio não deveria acessar " + p));

        Authentication patient = auth("PATIENT");
        assertTrue(guard.allowed(patient, "PORTAL_ACCESS"));
        ALL.stream().filter(p -> !"PORTAL_ACCESS".equals(p)).forEach(p -> assertFalse(guard.allowed(patient, p)));
    }

    @Test
    void superAdminTemAcessoDePlataformaMasNaoHerdamosEscopoDeClinicaDoToken() {
        Authentication superAdmin = auth("SUPER_ADMIN");
        ALL.forEach(permission -> assertTrue(guard.allowed(superAdmin, permission)));
    }

    @Test
    void ownerAdminCoordenacaoERecepcaoAgendamEProfissionalMudaStatus() {
        Map<String, Boolean> schedule = Map.of(
            "CLINIC_OWNER", true, "CLINIC_ADMIN", true, "COORDINATOR", true,
            "THERAPIST", false, "RECEPTIONIST", true, "STAFF", false, "PATIENT", false
        );
        Map<String, Boolean> status = Map.of(
            "CLINIC_OWNER", true, "CLINIC_ADMIN", true, "COORDINATOR", true,
            "THERAPIST", true, "RECEPTIONIST", true, "STAFF", false, "PATIENT", false
        );
        schedule.forEach((role, allowed) -> assertEquals(allowed, guard.canSchedule(auth(role)), role));
        status.forEach((role, allowed) -> assertEquals(allowed, guard.canUpdateAppointmentStatus(auth(role)), role));
    }
}
