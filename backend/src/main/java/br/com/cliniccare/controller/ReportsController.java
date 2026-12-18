package br.com.cliniccare.controller;

import br.com.cliniccare.domain.AppUser;
import br.com.cliniccare.domain.Appointment;
import br.com.cliniccare.domain.FinancialEntry;
import br.com.cliniccare.repository.AppUserRepository;
import br.com.cliniccare.repository.AppointmentRepository;
import br.com.cliniccare.repository.FinancialEntryRepository;
import br.com.cliniccare.repository.PatientRepository;
import br.com.cliniccare.tenant.TenantAccess;
import br.com.cliniccare.tenant.TenantScope;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

@RestController
@RequestMapping("/api/reports")
public class ReportsController {
    private final FinancialEntryRepository finances;
    private final AppointmentRepository appointments;
    private final PatientRepository patients;
    private final AppUserRepository users;
    private final TenantScope scope;
    private final br.com.cliniccare.service.TenantPlanService planService;
    private final br.com.cliniccare.service.AuditService audit;

    public ReportsController(FinancialEntryRepository finances, AppointmentRepository appointments,
                             PatientRepository patients, AppUserRepository users, TenantScope scope,
                             br.com.cliniccare.service.TenantPlanService planService,
                             br.com.cliniccare.service.AuditService audit) {
        this.finances = finances; this.appointments = appointments; this.patients = patients;
        this.users = users; this.scope = scope; this.planService = planService; this.audit = audit;
    }

    @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'REPORTS_READ') and @permissionGuard.allowed(authentication, 'FINANCE_READ')")
    @GetMapping("/finance.csv") @Transactional(readOnly = true)
    public ResponseEntity<byte[]> financeCsv(@RequestParam(required = false) LocalDate from,
                                             @RequestParam(required = false) LocalDate to,
                                             @RequestParam(required = false) String type,
                                             @RequestParam(required = false) String employmentType) {
        planService.requireFeature("relatorios", "Relatórios");
        UUID tenant = TenantAccess.tenantId(); scope.activate(tenant);
        LocalDate start = from == null ? LocalDate.now().withDayOfMonth(1) : from;
        LocalDate end = to == null ? LocalDate.now() : to;
        if (end.isBefore(start)) throw new IllegalArgumentException("A data final deve ser igual ou posterior à inicial.");
        requireMaxPeriod(start, end);
        String normalizedType = type == null || type.isBlank() || "ALL".equalsIgnoreCase(type) ? null : type.toUpperCase(Locale.ROOT);
        if (normalizedType != null && !Set.of("INCOME", "EXPENSE").contains(normalizedType))
            throw new IllegalArgumentException("Tipo financeiro inválido.");
        String normalizedEmployment = employmentType == null || employmentType.isBlank() || "ALL".equalsIgnoreCase(employmentType) ? null : employmentType.toUpperCase(Locale.ROOT);
        if (normalizedEmployment != null && !Set.of("CLT", "SERVICE_PROVIDER").contains(normalizedEmployment))
            throw new IllegalArgumentException("Tipo de colaborador inválido.");
        Set<UUID> employeeIds = normalizedEmployment == null ? Set.of() : users.findAllByTenantIdOrderByFullNameAsc(tenant).stream()
            .filter(u -> normalizedEmployment.equals(u.getEmploymentType())).map(AppUser::getId).collect(java.util.stream.Collectors.toSet());
        StringBuilder csv = new StringBuilder("tipo;descricao;categoria;colaborador;regime;valor;vencimento;status;pagamento\n");
        Map<UUID, AppUser> employeesById = users.findAllByTenantIdOrderByFullNameAsc(tenant).stream().collect(java.util.stream.Collectors.toMap(AppUser::getId, u -> u));
        for (FinancialEntry entry : finances.findAllByTenantIdOrderByDueDateDesc(tenant)) {
            if (entry.getDueDate().isBefore(start) || entry.getDueDate().isAfter(end)) continue;
            if (normalizedType != null && !normalizedType.equals(entry.getEntryType())) continue;
            if (normalizedEmployment != null && (entry.getEmployeeId() == null || !employeeIds.contains(entry.getEmployeeId()))) continue;
            AppUser employee = entry.getEmployeeId() == null ? null : employeesById.get(entry.getEmployeeId());
            csv.append(csv(entry.getEntryType())).append(';').append(csv(entry.getDescription())).append(';')
                .append(csv(entry.getCategory())).append(';').append(csv(employee == null ? null : employee.getFullName())).append(';')
                .append(csv(employee == null ? null : employee.getEmploymentType())).append(';').append(csvNumber(entry.getAmount())).append(';')
                .append(entry.getDueDate()).append(';').append(entry.getStatus()).append(';')
                .append(csv(entry.getPaymentMethod())).append('\n');
        }
        return csvResponse("relatorio-financeiro.csv", csv.toString());
    }

    @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'REPORTS_READ')")
    @GetMapping("/appointments.csv") @Transactional(readOnly = true)
    public ResponseEntity<byte[]> appointmentsCsv(@RequestParam Instant from, @RequestParam Instant to) {
        planService.requireFeature("relatorios", "Relatórios");
        UUID tenant = TenantAccess.tenantId(); scope.activate(tenant);
        if (!to.isAfter(from)) throw new IllegalArgumentException("O fim do período deve ser posterior ao início.");
        if (Duration.between(from, to).compareTo(Duration.ofDays(366)) > 0) throw new IllegalArgumentException("O período do relatório deve ser de no máximo 366 dias.");
        StringBuilder csv = new StringBuilder("titulo;inicio;fim;paciente;profissional;status\n");
        Map<UUID, String> patientNames = new HashMap<>();
        Map<UUID, String> professionalNames = new HashMap<>();
        for (Appointment appointment : appointments.findAllByTenantIdAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(tenant, from, to)) {
            String patientName = patientNames.computeIfAbsent(appointment.getPatientId(), id -> patients.findByIdAndTenantId(id,tenant).map(p -> p.getSocialName()==null||p.getSocialName().isBlank()?p.getFullName():p.getSocialName()).orElse("Paciente"));
            String professionalName = professionalNames.computeIfAbsent(appointment.getTherapistId(), id -> users.findByIdAndTenantId(id,tenant).map(AppUser::getFullName).orElse("Profissional"));
            csv.append(csv(appointment.getTitle())).append(';').append(appointment.getStartsAt()).append(';')
                .append(appointment.getEndsAt()).append(';').append(csv(patientName)).append(';')
                .append(csv(professionalName)).append(';').append(appointment.getStatus()).append('\n');
        }
        return csvResponse("relatorio-agenda.csv", csv.toString());
    }

    @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'PAYROLL_READ')")
    @GetMapping("/payroll") @Transactional(readOnly = true)
    public Map<String, Object> payroll(@RequestParam(required = false) String month,
                                       @RequestParam(required = false) LocalDate from,
                                       @RequestParam(required = false) LocalDate to) {
        planService.requireFeature("relatorios", "Relatórios"); planService.requireFeature("folha", "Remuneração e repasse");
        UUID tenant = TenantAccess.tenantId(); scope.activate(tenant);
        PayrollResult result = calculateSelectedPayroll(tenant, month, from, to);
        return payrollView(result, from, to);
    }

    private Map<String,Object> payrollView(PayrollResult result, LocalDate from, LocalDate to) {
        Map<String,Object> view=new LinkedHashMap<>();
        view.put("month",result.month());view.put("from",from);view.put("to",to);
        view.put("completedAppointments",result.completedAppointments());view.put("totalHours",result.totalHours());
        view.put("totalPayable",result.totalPayable());view.put("cltEmployees",result.cltEmployees());
        view.put("cltTotal",result.cltTotal());view.put("serviceProviders",result.serviceProviders());
        view.put("serviceProviderTotal",result.serviceProviderTotal());view.put("staff",result.staff());
        return view;
    }


    @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'PAYROLL_READ')")
    @GetMapping("/payroll.csv") @Transactional(readOnly = true)
    public ResponseEntity<byte[]> payrollCsv(@RequestParam(required = false) String month,
                                             @RequestParam(required = false) LocalDate from,
                                             @RequestParam(required = false) LocalDate to) {
        planService.requireFeature("relatorios", "Relatórios"); planService.requireFeature("folha", "Remuneração e repasse");
        UUID tenant = TenantAccess.tenantId(); scope.activate(tenant);
        PayrollResult result = calculateSelectedPayroll(tenant, month, from, to);
        StringBuilder csv = new StringBuilder("colaborador;perfil;regime;sessoes_agendadas;atendimentos_concluidos;faltas_justificadas;faltas_injustificadas;horas_agendadas;horas_realizadas;horas_de_falta_justificada;horas_de_falta_injustificada;horas_consideradas;regra_pagamento;valor_base;valor_a_pagar;observacao\n");
        for (Map<String, Object> member : result.staff()) {
            csv.append(csv(String.valueOf(member.get("fullName")))).append(';')
                .append(csv(String.valueOf(member.get("roleLabel")))).append(';')
                .append(csv(String.valueOf(member.get("employmentTypeLabel")))).append(';')
                .append(member.get("scheduledAppointments")).append(';')
                .append(member.get("completedAppointments")).append(';')
                .append(member.get("absenceWithNotice")).append(';')
                .append(member.get("absenceWithoutNotice")).append(';')
                .append(member.get("scheduledHours")).append(';')
                .append(member.get("workedHours")).append(';')
                .append(member.get("absenceWithNoticeHours")).append(';')
                .append(member.get("absenceWithoutNoticeHours")).append(';')
                .append(csvNumber((BigDecimal) member.get("payableHours"))).append(';')
                .append(csv(String.valueOf(member.get("absencePolicyLabel")))).append(';')
                .append(csvNumber((BigDecimal) member.get("baseRate"))).append(';').append(csvNumber((BigDecimal) member.get("payableAmount"))).append(';')
                .append(csv(String.valueOf(member.get("note")))).append('\n');
        }
        csv.append("TOTAL CLT").append(";".repeat(14)).append(csvNumber(result.cltTotal())).append(";\n");
        csv.append("TOTAL PRESTADORES").append(";".repeat(14)).append(csvNumber(result.serviceProviderTotal())).append(";\n");
        csv.append("TOTAL GERAL").append(";".repeat(14)).append(csvNumber(result.totalPayable())).append(";\n");
        String exportPeriod = (from != null && to != null) ? from + "_" + to : result.month();
        exportPeriod = exportPeriod.replaceAll("[^0-9A-Za-z_-]", "_");
        return csvResponse("folha-pagamento-" + exportPeriod + ".csv", csv.toString());
    }

    @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'REPORTS_READ') and @permissionGuard.allowed(authentication, 'FINANCE_READ')")
    @GetMapping("/overview") @Transactional(readOnly = true)
    public Map<String, Object> overview() {
        planService.requireFeature("relatorios", "Relatórios");
        UUID tenant = TenantAccess.tenantId(); scope.activate(tenant);
        return Map.of("patients", patients.countByTenantIdAndStatus(tenant, "ACTIVE"),
            "appointments", appointments.countByTenantId(tenant),
            "financialEntries", finances.findAllByTenantIdOrderByDueDateDesc(tenant).size());
    }

    private PayrollResult calculateSelectedPayroll(UUID tenant, String monthValue, LocalDate from, LocalDate to) {
        if (from != null || to != null) {
            if (from == null || to == null) throw new IllegalArgumentException("Informe as duas datas do período.");
            if (to.isBefore(from)) throw new IllegalArgumentException("A data final deve ser igual ou posterior à inicial.");
            requireMaxPeriod(from, to);
            return calculatePayroll(tenant, from, to.plusDays(1), from + " a " + to);
        }
        YearMonth month;
        try { month = monthValue == null || monthValue.isBlank() ? YearMonth.now(ZoneId.of("America/Sao_Paulo")) : YearMonth.parse(monthValue); }
        catch (RuntimeException ex) { throw new IllegalArgumentException("Informe o mês no formato AAAA-MM."); }
        return calculatePayroll(tenant, month.atDay(1), month.plusMonths(1).atDay(1), month.toString());
    }

    private PayrollResult calculatePayroll(UUID tenant, LocalDate startDate, LocalDate endExclusive, String periodLabel) {
        if (!endExclusive.isAfter(startDate)) throw new IllegalArgumentException("Período inválido.");
        ZoneId zone = ZoneId.of("America/Sao_Paulo");
        Instant from = startDate.atStartOfDay(zone).toInstant();
        Instant to = endExclusive.atStartOfDay(zone).toInstant();
        List<Appointment> monthAppointments = appointments
            .findAllByTenantIdAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(tenant, from, to);

        Map<UUID, List<Appointment>> byProfessional = new HashMap<>();
        Set<String> payrollStatuses = Set.of("SCHEDULED", "CONFIRMED", "IN_PROGRESS", "COMPLETED", "NO_SHOW_NOTICE", "NO_SHOW");
        for (Appointment appointment : monthAppointments) {
            // Cancelados ficam fora. Sessões ainda agendadas entram na prévia até serem concluídas,
            // canceladas ou classificadas como falta.
            if (payrollStatuses.contains(appointment.getStatus()))
                byProfessional.computeIfAbsent(appointment.getTherapistId(), ignored -> new ArrayList<>()).add(appointment);
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        BigDecimal totalPayable = BigDecimal.ZERO;
        BigDecimal cltTotal = BigDecimal.ZERO;
        BigDecimal serviceProviderTotal = BigDecimal.ZERO;
        BigDecimal totalWorkedMinutes = BigDecimal.ZERO;
        long completedCount = 0;
        long cltEmployees = 0;
        long serviceProviders = 0;
        for (AppUser user : users.findAllByTenantIdOrderByFullNameAsc(tenant)) {
            if ("PATIENT".equals(user.getRole()) || "CLINIC_OWNER".equals(user.getRole())) continue;
            List<Appointment> own = byProfessional.getOrDefault(user.getId(), List.of());
            // Desligado/inativo só entra se teve produção no período (sem data de desligamento no schema,
            // não é seguro pagar mês integral de fixo mensal inativo sem atividade).
            if (!user.isActive() && own.isEmpty()) continue;
            long workedMinutes = minutesForStatus(own, "COMPLETED");
            long scheduledMinutes = minutesForStatuses(own, Set.of("SCHEDULED", "CONFIRMED", "IN_PROGRESS"));
            long noticeAbsenceMinutes = minutesForStatus(own, "NO_SHOW_NOTICE");
            long noNoticeAbsenceMinutes = minutesForStatus(own, "NO_SHOW");
            long allMinutes = workedMinutes + scheduledMinutes + noticeAbsenceMinutes + noNoticeAbsenceMinutes;
            String employmentType = Optional.ofNullable(user.getEmploymentType()).orElse("SERVICE_PROVIDER");
            String policy = Optional.ofNullable(user.getPayrollAbsencePolicy()).orElse("INTEGRAL");
            if (!Set.of("INTEGRAL", "WITHOUT_ABSENCES", "WITHOUT_JUSTIFIED_ABSENCES").contains(policy)) policy = "INTEGRAL";
            if ("CLT".equals(employmentType)) cltEmployees++; else serviceProviders++;

            boolean monthlyFixed = "CLT".equals(employmentType) || !"THERAPIST".equals(user.getRole());
            // Terapeuta PJ recebe pela produção realizada: somente atendimentos concluídos compõem o valor variável.
            // Agendamentos, faltas e cancelamentos permanecem visíveis como indicadores, mas não geram pagamento.
            long payableMinutes = monthlyFixed ? 0 : switch(policy){
                case "WITHOUT_ABSENCES" -> workedMinutes;
                case "WITHOUT_JUSTIFIED_ABSENCES" -> workedMinutes + noNoticeAbsenceMinutes;
                default -> workedMinutes + noticeAbsenceMinutes + noNoticeAbsenceMinutes;
            };
            BigDecimal scheduledHours = hours(scheduledMinutes);
            BigDecimal workedHours = hours(workedMinutes);
            BigDecimal noticeAbsenceHours = hours(noticeAbsenceMinutes);
            BigDecimal noNoticeAbsenceHours = hours(noNoticeAbsenceMinutes);
            BigDecimal payableHours = hours(payableMinutes);
            BigDecimal baseRate = monthlyFixed ? user.getMonthlySalary() : user.getHourlyRate();
            boolean configured = baseRate != null && baseRate.signum() > 0;
            BigDecimal payable = BigDecimal.ZERO;
            String note;
            if (!configured) note = "Remuneração não configurada. Edite o colaborador na tela Equipe.";
            else if (monthlyFixed) {
                payable = proratedMonthlyAmount(baseRate, startDate, endExclusive);
                note = "Valor bruto mensal fixo, proporcional aos dias do intervalo selecionado.";
                if ("CLT".equals(employmentType)) note = "Salário mensal CLT fixo, proporcional ao período. As faltas ficam no histórico e não geram desconto automático nesta versão.";
                else note = "Prestador PJ sem produção por atendimento: valor bruto mensal contratado, proporcional ao período.";
            } else {
                payable = BigDecimal.valueOf(payableMinutes).divide(BigDecimal.valueOf(60), 6, RoundingMode.HALF_UP)
                    .multiply(baseRate).setScale(2, RoundingMode.HALF_UP);
                note = switch(policy){case "WITHOUT_ABSENCES" -> "Somente atendimentos concluídos × valor por hora; faltas não são pagas.";case "WITHOUT_JUSTIFIED_ABSENCES" -> "Atendimentos concluídos e faltas injustificadas × valor por hora; faltas justificadas não são pagas.";default -> "Atendimentos concluídos e faltas (justificadas e injustificadas) × valor por hora, conforme regra integral.";};
            }

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", user.getId()); row.put("fullName", user.getFullName()); row.put("email", user.getEmail());
            row.put("role", user.getRole()); row.put("roleLabel", roleLabel(user.getRole()));
            row.put("employmentType", employmentType);
            row.put("employmentTypeLabel", "CLT".equals(employmentType) ? "CLT · Fixo mensal" : monthlyFixed ? "Prestador PJ · Fixo mensal" : "Prestador de serviço · Por hora");
            row.put("compensationMode", monthlyFixed ? "MONTHLY_FIXED" : "HOURLY");
            row.put("scheduledAppointments", own.stream().filter(a -> Set.of("SCHEDULED", "CONFIRMED", "IN_PROGRESS").contains(a.getStatus())).count());
            row.put("completedAppointments", own.stream().filter(a -> "COMPLETED".equals(a.getStatus())).count());
            row.put("absenceWithNotice", own.stream().filter(a -> "NO_SHOW_NOTICE".equals(a.getStatus())).count());
            row.put("absenceWithoutNotice", own.stream().filter(a -> "NO_SHOW".equals(a.getStatus())).count());
            row.put("hours", workedHours); row.put("workedHours", workedHours); row.put("scheduledHours", scheduledHours);
            row.put("absenceWithNoticeHours", noticeAbsenceHours); row.put("absenceWithoutNoticeHours", noNoticeAbsenceHours);
            row.put("payableHours", payableHours); row.put("baseRate", baseRate == null ? BigDecimal.ZERO : baseRate.setScale(2, RoundingMode.HALF_UP));
            row.put("payableAmount", payable); row.put("configured", configured); row.put("absencePolicy", policy);
            row.put("absencePolicyLabel", monthlyFixed ? "Fixo mensal" : policyLabel(policy));row.put("active", user.isActive()); row.put("note", note);
            rows.add(row);
            if (configured) {
                totalPayable = totalPayable.add(payable);
                if ("CLT".equals(employmentType)) cltTotal = cltTotal.add(payable);
                else serviceProviderTotal = serviceProviderTotal.add(payable);
            }
            totalWorkedMinutes = totalWorkedMinutes.add(BigDecimal.valueOf(workedMinutes));
            completedCount += own.stream().filter(a -> "COMPLETED".equals(a.getStatus())).count();
        }
        rows.sort(Comparator.comparing((Map<String, Object> row) -> String.valueOf(row.get("fullName")), String.CASE_INSENSITIVE_ORDER));
        BigDecimal totalHours = totalWorkedMinutes.divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
        return new PayrollResult(periodLabel, completedCount, totalHours,
            totalPayable.setScale(2, RoundingMode.HALF_UP), cltEmployees,
            cltTotal.setScale(2, RoundingMode.HALF_UP), serviceProviders,
            serviceProviderTotal.setScale(2, RoundingMode.HALF_UP), rows);
    }

    private BigDecimal proratedMonthlyAmount(BigDecimal monthlyRate, LocalDate start, LocalDate endExclusive) {
        BigDecimal total=BigDecimal.ZERO;YearMonth cursor=YearMonth.from(start);
        while(cursor.atDay(1).isBefore(endExclusive)) {
            LocalDate monthStart=cursor.atDay(1);LocalDate monthEnd=cursor.plusMonths(1).atDay(1);
            LocalDate overlapStart=start.isAfter(monthStart)?start:monthStart;
            LocalDate overlapEnd=endExclusive.isBefore(monthEnd)?endExclusive:monthEnd;
            long coveredDays=java.time.temporal.ChronoUnit.DAYS.between(overlapStart,overlapEnd);
            if(coveredDays>0) total=total.add(monthlyRate.multiply(BigDecimal.valueOf(coveredDays))
                .divide(BigDecimal.valueOf(cursor.lengthOfMonth()),6,RoundingMode.HALF_UP));
            cursor=cursor.plusMonths(1);
        }
        return total.setScale(2,RoundingMode.HALF_UP);
    }

    private long minutesForStatus(List<Appointment> appointments, String status) {
        return minutesForStatuses(appointments, Set.of(status));
    }

    private long minutesForStatuses(List<Appointment> appointments, Set<String> statuses) {
        return appointments.stream().filter(a -> statuses.contains(a.getStatus()))
            .mapToLong(a -> Math.max(0, Duration.between(a.getStartsAt(), a.getEndsAt()).toMinutes())).sum();
    }

    private BigDecimal hours(long minutes) {
        return BigDecimal.valueOf(minutes).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
    }

    private String policyLabel(String policy) {
        return switch (policy) {
            case "WITHOUT_ABSENCES" -> "Somente concluídos (faltas não pagas)";
            case "WITHOUT_JUSTIFIED_ABSENCES" -> "Concluídos + faltas injustificadas";
            default -> "Integral (concluídos + faltas)";
        };
    }
    private void requireMaxPeriod(LocalDate start, LocalDate end) {
        if (java.time.temporal.ChronoUnit.DAYS.between(start, end) > 366)
            throw new IllegalArgumentException("O período do relatório deve ser de no máximo 366 dias.");
    }

    private String roleLabel(String role) {
        return switch (role) {
            case "CLINIC_ADMIN" -> "Administrador"; case "COORDINATOR" -> "Coordenação";
            case "THERAPIST" -> "Terapeuta"; case "RECEPTIONIST" -> "Recepção"; case "STAFF" -> "Apoio";
            default -> role;
        };
    }
    private ResponseEntity<byte[]> csvResponse(String filename, String content) {
        // Exportação sensível: auditoria + sem cache.
        audit.log(TenantAccess.tenantId(), TenantAccess.userId(), "REPORT_EXPORTED", "REPORT", null, Map.of("file", filename));
        return ResponseEntity.ok().contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
            .header(HttpHeaders.CACHE_CONTROL, "no-store")
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename)
            .body(("\uFEFF" + content).getBytes(StandardCharsets.UTF_8));
    }
    private String csv(String value) {
        if (value == null) return "\"\"";
        String safe = value;
        String trimmed = safe.stripLeading();
        if (!trimmed.isEmpty() && "=+-@\t\r".indexOf(trimmed.charAt(0)) >= 0) safe = "'" + safe;
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }
    private String csvNumber(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }
    private record PayrollResult(String month, long completedAppointments, BigDecimal totalHours,
                                 BigDecimal totalPayable, long cltEmployees, BigDecimal cltTotal,
                                 long serviceProviders, BigDecimal serviceProviderTotal,
                                 List<Map<String, Object>> staff) {}
}
