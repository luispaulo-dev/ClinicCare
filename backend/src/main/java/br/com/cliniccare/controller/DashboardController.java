package br.com.cliniccare.controller;

import br.com.cliniccare.domain.*;
import br.com.cliniccare.repository.*;
import br.com.cliniccare.security.PermissionGuard;
import br.com.cliniccare.service.TenantPlanService;
import br.com.cliniccare.service.TherapistAccessService;
import br.com.cliniccare.tenant.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {
    private final PatientRepository patients;
    private final AppointmentRepository appointments;
    private final FinancialEntryRepository finances;
    private final AppUserRepository users;
    private final TenantScope scope;
    private final TenantPlanService planService;
    private final TherapistAccessService therapistAccess;
    private final PermissionGuard permissionGuard;

    public DashboardController(PatientRepository p, AppointmentRepository a, FinancialEntryRepository f,
                               AppUserRepository u, TenantScope s, TenantPlanService ps,
                               TherapistAccessService tas, PermissionGuard permissionGuard) {
        this.patients = p;
        this.appointments = a;
        this.finances = f;
        this.users = u;
        this.scope = s;
        this.planService = ps;
        this.therapistAccess = tas;
        this.permissionGuard = permissionGuard;
    }

    @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'DASHBOARD_READ')")
    @GetMapping
    @Transactional(readOnly = true)
    public Map<String, Object> dashboard() {
        planService.requireFeature("agenda", "Assinatura ativa");
        UUID t = TenantAccess.tenantId();
        scope.activate(t);
        String role = TenantAccess.principal().role();
        boolean canFinance = permissionGuard.allowed(SecurityContextHolder.getContext().getAuthentication(), "FINANCE_READ")
            && planService.hasFeature("financeiro");

        ZoneId clinicZone = ZoneId.of("America/Sao_Paulo");
        LocalDate clinicToday = LocalDate.now(clinicZone);
        Instant start = clinicToday.atStartOfDay(clinicZone).toInstant();
        Instant end = clinicToday.plusDays(1).atStartOfDay(clinicZone).toInstant();

        List<Appointment> today = appointments
            .findAllByTenantIdAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(t, start, end);
        if (!Set.of("CLINIC_OWNER", "CLINIC_ADMIN", "RECEPTIONIST", "COORDINATOR").contains(role)) {
            today = today.stream().filter(a -> TenantAccess.userId().equals(a.getTherapistId())).toList();
        }

        long activePatients = "THERAPIST".equals(role)
            ? therapistAccess.linkedPatientIds(t, TenantAccess.userId()).size()
            : patients.countByTenantIdAndStatus(t, "ACTIVE");

        Map<UUID, String> patientNames = new HashMap<>();
        for (Appointment appointment : today) {
            patients.findByIdAndTenantId(appointment.getPatientId(), t).ifPresent(patient ->
                patientNames.put(patient.getId(),
                    patient.getSocialName() != null && !patient.getSocialName().isBlank()
                        ? patient.getSocialName()
                        : patient.getFullName()));
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("activePatients", activePatients);
        response.put("activeTeam", users.findAllByTenantIdOrderByFullNameAsc(t).stream()
            .filter(AppUser::isActive)
            .filter(u -> !Set.of("PATIENT", "CLINIC_OWNER").contains(u.getRole()))
            .count());
        response.put("appointmentsToday", today.size());
        response.put("pendingAppointments", today.stream().filter(a -> Set.of("SCHEDULED", "CONFIRMED").contains(a.getStatus())).count());
        if (canFinance) {
            List<FinancialEntry> month = finances.findAllByTenantIdOrderByDueDateDesc(t).stream()
                .filter(e -> e.getDueDate().getMonth() == clinicToday.getMonth() && e.getDueDate().getYear() == clinicToday.getYear())
                .toList();
            BigDecimal income = month.stream()
                .filter(e -> "INCOME".equals(e.getEntryType()) && "PAID".equals(e.getStatus()))
                .map(FinancialEntry::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal expense = month.stream()
                .filter(e -> "EXPENSE".equals(e.getEntryType()) && "PAID".equals(e.getStatus()))
                .map(FinancialEntry::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
            response.put("monthlyIncome", income);
            response.put("monthlyExpense", expense);
            response.put("monthlyBalance", income.subtract(expense));
        }
        response.put("today", today.stream().map(a -> Map.of(
            "id", a.getId(),
            "title", a.getTitle(),
            "startsAt", a.getStartsAt(),
            "endsAt", a.getEndsAt(),
            "status", a.getStatus(),
            "patientId", a.getPatientId(),
            "patientName", patientNames.getOrDefault(a.getPatientId(), "Paciente")
        )).toList());
        return response;
    }
}
