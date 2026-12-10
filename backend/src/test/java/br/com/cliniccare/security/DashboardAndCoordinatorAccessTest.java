package br.com.cliniccare.security;

import br.com.cliniccare.controller.DashboardController;
import br.com.cliniccare.domain.Appointment;
import br.com.cliniccare.domain.FinancialEntry;
import br.com.cliniccare.domain.AppUser;
import br.com.cliniccare.repository.AppUserRepository;
import br.com.cliniccare.repository.AppointmentRepository;
import br.com.cliniccare.repository.FinancialEntryRepository;
import br.com.cliniccare.repository.PatientRepository;
import br.com.cliniccare.service.TenantPlanService;
import br.com.cliniccare.service.TherapistAccessService;
import br.com.cliniccare.tenant.TenantScope;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class DashboardAndCoordinatorAccessTest {

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(UUID userId, UUID tenantId, String role) {
        AuthPrincipal principal = new AuthPrincipal(userId, tenantId, "user@clinica.test", role, "Usuário", null);
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + role)))
        );
    }

    @Test
    void dashboardOmiteDadosFinanceirosParaRecepcaoETerapeuta() {
        UUID tenantId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        authenticate(userId, tenantId, "RECEPTIONIST");

        PatientRepository patients = mock(PatientRepository.class);
        AppointmentRepository appointments = mock(AppointmentRepository.class);
        FinancialEntryRepository finances = mock(FinancialEntryRepository.class);
        AppUserRepository users = mock(AppUserRepository.class);
        TenantScope scope = mock(TenantScope.class);
        TenantPlanService planService = mock(TenantPlanService.class);
        TherapistAccessService therapistAccess = mock(TherapistAccessService.class);

        when(appointments.findAllByTenantIdAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(eq(tenantId), any(), any()))
            .thenReturn(List.of());
        when(patients.countByTenantIdAndStatus(tenantId, "ACTIVE")).thenReturn(5L);
        AppUser owner = new AppUser(); owner.setTenantId(tenantId); owner.setRole("CLINIC_OWNER"); owner.setActive(true);
        AppUser patient = new AppUser(); patient.setTenantId(tenantId); patient.setRole("PATIENT"); patient.setActive(true);
        AppUser therapist = new AppUser(); therapist.setTenantId(tenantId); therapist.setRole("THERAPIST"); therapist.setActive(true);
        when(users.findAllByTenantIdOrderByFullNameAsc(tenantId)).thenReturn(List.of(owner, patient, therapist));

        DashboardController controller = new DashboardController(
            patients, appointments, finances, users, scope, planService, therapistAccess, new PermissionGuard()
        );

        Map<String, Object> result = controller.dashboard();
        assertFalse(result.containsKey("monthlyIncome"));
        assertFalse(result.containsKey("monthlyExpense"));
        assertFalse(result.containsKey("monthlyBalance"));
        assertEquals(1L, result.get("activeTeam"), "Proprietário e paciente não devem compor o total de equipe ativa.");
        verifyNoInteractions(finances);
    }

    @Test
    void dashboardParaCoordenacaoRetornaAgendaGeralSemDadosFinanceiros() {
        UUID tenantId = UUID.randomUUID();
        UUID coordinatorId = UUID.randomUUID();
        UUID therapistId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        authenticate(coordinatorId, tenantId, "COORDINATOR");

        PatientRepository patients = mock(PatientRepository.class);
        AppointmentRepository appointments = mock(AppointmentRepository.class);
        FinancialEntryRepository finances = mock(FinancialEntryRepository.class);
        AppUserRepository users = mock(AppUserRepository.class);
        TenantScope scope = mock(TenantScope.class);
        TenantPlanService planService = mock(TenantPlanService.class);
        TherapistAccessService therapistAccess = mock(TherapistAccessService.class);

        Appointment ap = new Appointment();
        // Simula uma entidade já persistida: o ID é gerado pelo JPA no banco.
        ReflectionTestUtils.setField(ap, "id", UUID.randomUUID());
        ap.setTenantId(tenantId);
        ap.setPatientId(patientId);
        ap.setTherapistId(therapistId);
        ap.setTitle("Sessão");
        ap.setStartsAt(Instant.now());
        ap.setEndsAt(Instant.now().plusSeconds(3600));
        ap.setStatus("SCHEDULED");

        FinancialEntry entry = new FinancialEntry();
        entry.setEntryType("INCOME");
        entry.setStatus("PAID");
        entry.setAmount(new BigDecimal("200.00"));
        entry.setDueDate(LocalDate.now(ZoneId.of("America/Sao_Paulo")));

        when(planService.hasFeature("financeiro")).thenReturn(true);
        when(appointments.findAllByTenantIdAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(eq(tenantId), any(), any()))
            .thenReturn(List.of(ap));
        when(patients.countByTenantIdAndStatus(tenantId, "ACTIVE")).thenReturn(1L);
        when(patients.findByIdAndTenantId(patientId, tenantId)).thenReturn(Optional.empty());
        when(users.countByTenantIdAndActiveTrueAndRoleNot(tenantId, "PATIENT")).thenReturn(2L);
        when(finances.findAllByTenantIdOrderByDueDateDesc(tenantId)).thenReturn(List.of(entry));

        DashboardController controller = new DashboardController(
            patients, appointments, finances, users, scope, planService, therapistAccess, new PermissionGuard()
        );

        Map<String, Object> result = controller.dashboard();
        assertEquals(1, result.get("appointmentsToday"));
        assertFalse(result.containsKey("monthlyBalance"), "Coordenação não deve ver financeiro no dashboard.");
    }


    @Test
    void dashboardDoAdministradorMostraAgendaGeralEFinanceiroAutorizado() {
        UUID tenantId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        UUID therapistId = UUID.randomUUID();
        UUID patientId = UUID.randomUUID();
        authenticate(adminId, tenantId, "CLINIC_ADMIN");

        PatientRepository patients = mock(PatientRepository.class);
        AppointmentRepository appointments = mock(AppointmentRepository.class);
        FinancialEntryRepository finances = mock(FinancialEntryRepository.class);
        AppUserRepository users = mock(AppUserRepository.class);
        TenantScope scope = mock(TenantScope.class);
        TenantPlanService planService = mock(TenantPlanService.class);
        TherapistAccessService therapistAccess = mock(TherapistAccessService.class);

        Appointment appointment = new Appointment();
        // Simula uma entidade já persistida: o ID é gerado pelo JPA no banco.
        ReflectionTestUtils.setField(appointment, "id", UUID.randomUUID());
        appointment.setTenantId(tenantId);
        appointment.setPatientId(patientId);
        appointment.setTherapistId(therapistId);
        appointment.setTitle("Sessão da clínica");
        appointment.setStartsAt(Instant.now());
        appointment.setEndsAt(Instant.now().plusSeconds(3600));
        appointment.setStatus("SCHEDULED");

        when(planService.hasFeature("financeiro")).thenReturn(true);
        when(appointments.findAllByTenantIdAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(eq(tenantId), any(), any()))
            .thenReturn(List.of(appointment));
        when(patients.countByTenantIdAndStatus(tenantId, "ACTIVE")).thenReturn(4L);
        when(patients.findByIdAndTenantId(patientId, tenantId)).thenReturn(Optional.empty());
        when(users.countByTenantIdAndActiveTrueAndRoleNot(tenantId, "PATIENT")).thenReturn(3L);
        when(finances.findAllByTenantIdOrderByDueDateDesc(tenantId)).thenReturn(List.of());

        DashboardController controller = new DashboardController(
            patients, appointments, finances, users, scope, planService, therapistAccess, new PermissionGuard()
        );

        Map<String, Object> result = controller.dashboard();
        assertEquals(1, result.get("appointmentsToday"));
        assertTrue(result.containsKey("monthlyBalance"));
        assertEquals(BigDecimal.ZERO, result.get("monthlyBalance"));
    }

    @Test
    void administradorPodeConsultarEAgendarAgendamentoDeOutroProfissional() {
        UUID tenantId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        Appointment appointment = new Appointment();
        appointment.setTenantId(tenantId);
        appointment.setTherapistId(UUID.randomUUID());

        TherapistAccessService service = new TherapistAccessService(mock(JdbcTemplate.class));
        authenticate(adminId, tenantId, "CLINIC_ADMIN");
        assertDoesNotThrow(() -> service.requireAppointment(appointment));
        assertTrue(new PermissionGuard().canSchedule(SecurityContextHolder.getContext().getAuthentication()));
    }

    @Test
    void coordenacaoPodeVisualizarAgendamentoDeOutroProfissionalMasTerapeutaNao() {
        UUID tenantId = UUID.randomUUID();
        UUID coordinatorId = UUID.randomUUID();
        UUID therapistId = UUID.randomUUID();
        UUID otherTherapistId = UUID.randomUUID();

        Appointment ap = new Appointment();
        ap.setTenantId(tenantId);
        ap.setTherapistId(otherTherapistId);

        TherapistAccessService service = new TherapistAccessService(mock(JdbcTemplate.class));

        authenticate(coordinatorId, tenantId, "COORDINATOR");
        assertDoesNotThrow(() -> service.requireAppointment(ap));

        authenticate(therapistId, tenantId, "THERAPIST");
        assertThrows(AccessDeniedException.class, () -> service.requireAppointment(ap));
    }
}
