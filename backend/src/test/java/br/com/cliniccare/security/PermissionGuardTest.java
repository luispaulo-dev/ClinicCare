package br.com.cliniccare.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class PermissionGuardTest {
    private final PermissionGuard guard = new PermissionGuard();

    private Authentication auth(String role) {
        AuthPrincipal principal = new AuthPrincipal(UUID.randomUUID(), UUID.randomUUID(), "usuario@clinica.test", role, "Usuário Teste", null);
        return new UsernamePasswordAuthenticationToken(principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }

    @Test void proprietarioTemAcessoTotal() {
        assertTrue(guard.allowed(auth("CLINIC_OWNER"), "FINANCE_WRITE"));
        assertTrue(guard.allowed(auth("CLINIC_OWNER"), "LGPD_MANAGE"));
    }

    @Test void coordenacaoGerenciaAgendaSemProntuarioFinanceiroFolhaOuCatalogos() {
        Authentication coordinator = auth("COORDINATOR");
        assertTrue(guard.allowed(coordinator, "DASHBOARD_READ"));
        assertTrue(guard.allowed(coordinator, "APPOINTMENTS_READ"));
        assertTrue(guard.allowed(coordinator, "TEAM_READ"));
        assertFalse(guard.allowed(coordinator, "FINANCE_READ"));
        assertFalse(guard.allowed(coordinator, "FINANCE_WRITE"));
        assertFalse(guard.allowed(coordinator, "PAYROLL_READ"));
        assertFalse(guard.allowed(coordinator, "CLINICAL_READ"));
        assertFalse(guard.allowed(coordinator, "CLINICAL_WRITE"));
        assertFalse(guard.allowed(coordinator, "CATALOG_WRITE"));
        assertFalse(guard.allowed(coordinator, "TEAM_WRITE"));
        assertTrue(guard.canSchedule(coordinator));
        assertTrue(guard.canUpdateAppointmentStatus(coordinator));
    }

    @Test void administradorSemProntuarioLgpdNemEscritaDePlataformaMasComFolha() {
        Authentication admin = auth("CLINIC_ADMIN");
        assertTrue(guard.allowed(admin, "FINANCE_WRITE"));
        assertTrue(guard.allowed(admin, "PAYROLL_READ"));
        assertTrue(guard.allowed(admin, "PLATFORM_READ"));
        assertFalse(guard.allowed(admin, "CLINICAL_READ"));
        assertFalse(guard.allowed(admin, "CLINICAL_WRITE"));
        assertFalse(guard.allowed(admin, "LGPD_MANAGE"));
        assertFalse(guard.allowed(admin, "PLATFORM_WRITE"));
        assertTrue(guard.canSchedule(admin));
        assertTrue(guard.canUpdateAppointmentStatus(admin));
    }

    @Test void terapeutaTemAcessoClinicoMasNaoAdministrativo() {
        assertTrue(guard.allowed(auth("THERAPIST"), "CLINICAL_WRITE"));
        assertTrue(guard.allowed(auth("THERAPIST"), "PATIENTS_READ"));
        assertFalse(guard.allowed(auth("THERAPIST"), "TEAM_WRITE"));
        assertFalse(guard.allowed(auth("THERAPIST"), "FINANCE_READ"));
    }

    @Test void recepcaoNaoTemAcessoFinanceiroNemClinico() {
        Authentication receptionist = auth("RECEPTIONIST");
        assertTrue(guard.allowed(receptionist, "DASHBOARD_READ"));
        assertTrue(guard.allowed(receptionist, "APPOINTMENTS_READ"));
        assertFalse(guard.allowed(receptionist, "FINANCE_READ"));
        assertFalse(guard.allowed(receptionist, "CLINICAL_READ"));
    }

    @Test void equipeDeApoioTemPermissoesMinimas() {
        assertTrue(guard.allowed(auth("STAFF"), "CLINIC_READ"));
        assertTrue(guard.allowed(auth("STAFF"), "NOTIFICATIONS_READ"));
        assertTrue(guard.allowed(auth("STAFF"), "APPOINTMENTS_READ"));
        assertFalse(guard.allowed(auth("STAFF"), "PATIENTS_READ"));
    }

    @Test void pacienteFicaRestritoAoPortal() {
        assertTrue(guard.allowed(auth("PATIENT"), "PORTAL_ACCESS"));
        assertFalse(guard.allowed(auth("PATIENT"), "CLINICAL_READ"));
        assertFalse(guard.allowed(auth("PATIENT"), "FINANCE_READ"));
    }

    @Test void proprietarioAdminCoordenacaoERecepcaoPodemAgendar() {
        assertTrue(guard.canSchedule(auth("CLINIC_OWNER")));
        assertTrue(guard.canSchedule(auth("CLINIC_ADMIN")));
        assertTrue(guard.canSchedule(auth("COORDINATOR")));
        assertTrue(guard.canSchedule(auth("RECEPTIONIST")));
        assertFalse(guard.canSchedule(auth("THERAPIST")));
        assertFalse(guard.canSchedule(auth("STAFF")));
    }

    @Test void profissionalPodeAlterarSomenteOStatusDosPropriosAtendimentos() {
        assertTrue(guard.canUpdateAppointmentStatus(auth("THERAPIST")));
        assertTrue(guard.canUpdateAppointmentStatus(auth("RECEPTIONIST")));
        assertTrue(guard.canUpdateAppointmentStatus(auth("CLINIC_OWNER")));
        assertTrue(guard.canUpdateAppointmentStatus(auth("CLINIC_ADMIN")));
        assertTrue(guard.canUpdateAppointmentStatus(auth("COORDINATOR")));
        assertFalse(guard.canUpdateAppointmentStatus(auth("STAFF")));
    }

    @Test void autenticacaoAusenteOuSemPrincipalEsperadoNegaAcesso() {
        assertFalse(guard.allowed(null, "CLINIC_READ"));
        assertFalse(guard.allowed(UsernamePasswordAuthenticationToken.unauthenticated("x", "y"), "CLINIC_READ"));
    }
}
