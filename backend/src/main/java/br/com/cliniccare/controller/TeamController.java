package br.com.cliniccare.controller;

import br.com.cliniccare.domain.AppUser;
import br.com.cliniccare.domain.Plan;
import br.com.cliniccare.domain.Subscription;
import br.com.cliniccare.repository.AppUserRepository;
import br.com.cliniccare.repository.AppointmentRepository;
import br.com.cliniccare.domain.Appointment;
import br.com.cliniccare.domain.Patient;
import br.com.cliniccare.repository.PatientRepository;
import br.com.cliniccare.repository.PlanRepository;
import br.com.cliniccare.repository.RefreshTokenRepository;
import br.com.cliniccare.repository.SubscriptionRepository;
import br.com.cliniccare.repository.TeamInvitationRepository;
import br.com.cliniccare.repository.TenantRepository;
import br.com.cliniccare.domain.TeamInvitation;
import br.com.cliniccare.domain.Tenant;
import br.com.cliniccare.tenant.TenantAccess;
import br.com.cliniccare.tenant.TenantScope;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.*;

@RestController
@RequestMapping("/api/team")
public class TeamController {
    private static final Set<String> ROLES = Set.of("CLINIC_ADMIN", "COORDINATOR", "THERAPIST", "RECEPTIONIST", "STAFF");
    private static final Set<String> EMPLOYMENT_TYPES = Set.of("CLT", "SERVICE_PROVIDER");
    private static final Set<String> PAYROLL_POLICIES = Set.of("INTEGRAL", "WITHOUT_ABSENCES", "WITHOUT_JUSTIFIED_ABSENCES");

    private final AppUserRepository users;
    private final SubscriptionRepository subscriptions;
    private final PlanRepository plans;
    private final PasswordEncoder encoder;
    private final TenantScope scope;
    private final RefreshTokenRepository refreshTokens;
    private final AppointmentRepository appointments;
    private final PatientRepository patients;
    private final TeamInvitationRepository invitations;
    private final TenantRepository tenants;
    private final String frontendUrl;
    private final br.com.cliniccare.service.TenantPlanService planService;
    private final br.com.cliniccare.service.AuditService audit;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;
    private final br.com.cliniccare.service.AuthService authService;

    public TeamController(AppUserRepository users, SubscriptionRepository subscriptions, PlanRepository plans,
                          PasswordEncoder encoder, TenantScope scope, RefreshTokenRepository refreshTokens, AppointmentRepository appointments, PatientRepository patients, TeamInvitationRepository invitations, TenantRepository tenants, @Value("${app.frontend-url}") String frontendUrl,
                          br.com.cliniccare.service.TenantPlanService planService,
                          br.com.cliniccare.service.AuditService audit,
                          org.springframework.jdbc.core.JdbcTemplate jdbc,
                          br.com.cliniccare.service.AuthService authService) {
        this.users = users; this.subscriptions = subscriptions; this.plans = plans; this.encoder = encoder;
        this.scope = scope; this.refreshTokens = refreshTokens; this.appointments = appointments; this.patients = patients; this.invitations = invitations; this.tenants = tenants; this.frontendUrl = frontendUrl;
        this.planService = planService; this.audit = audit; this.jdbc = jdbc; this.authService = authService;
    }

    public record MemberRequest(@NotBlank @Size(max = 180) String fullName, @Email @NotBlank @Size(max = 180) String email, @NotBlank String role,
                                @Size(max = 30) String specialtyCode, String password, String employmentType,
                                BigDecimal monthlySalary, BigDecimal hourlyRate, List<String> workDays,
                                LocalTime workStartTime, LocalTime workEndTime, Integer cltAbsenceCount,
                                String cltAbsenceMonth) {}

    public record InvitationRequest(@NotBlank String role) {}

    private boolean soloMode(UUID tenantId) {
        return tenants.findById(tenantId).map(Tenant::isSoloMode).orElse(false);
    }

    private void requireTeamMode(UUID tenantId) {
        if (soloMode(tenantId)) {
            throw new org.springframework.security.access.AccessDeniedException(
                "Este espaço está configurado como Autônomo sem equipe. A gestão de funcionários e convites não está disponível.");
        }
    }

    private boolean actorIsOwner() { return "CLINIC_OWNER".equals(TenantAccess.principal().role()); }
    private void requireCanAssignRole(String requestedRole) {
        if (!actorIsOwner() && Set.of("CLINIC_OWNER", "CLINIC_ADMIN").contains(requestedRole))
            throw new org.springframework.security.access.AccessDeniedException("Somente o proprietário pode criar ou promover administradores.");
    }
    private void requireOwnerForClinicalRole(String role) {
        // Quem define credencial/ativa terapeuta acessa prontuário por impersonação: só o proprietário.
        if (!actorIsOwner() && "THERAPIST".equals(role))
            throw new org.springframework.security.access.AccessDeniedException("Somente o proprietário pode criar, convidar, ativar ou redefinir a senha de terapeutas.");
    }
    private void requireCanManagePrivileged(AppUser target) {
        if (!actorIsOwner() && Set.of("CLINIC_OWNER", "CLINIC_ADMIN").contains(target.getRole()))
            throw new org.springframework.security.access.AccessDeniedException("Somente o proprietário pode gerenciar administradores.");
    }
    private void validateTemporaryPassword(String password) {
        if (password == null || password.length() < 10 || password.length() > 72)
            throw new IllegalArgumentException("Informe uma senha temporária de 10 a 72 caracteres.");
    }

    @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'TEAM_WRITE')")
    @PostMapping("/invitations") @Transactional
    public Map<String,Object> createInvitation(@RequestBody @Valid InvitationRequest request) {
        planService.requireFeature("agenda", "Assinatura ativa"); UUID tenant = TenantAccess.tenantId(); scope.activate(tenant); requireTeamMode(tenant);
        String role = request.role().trim().toUpperCase(Locale.ROOT); requireCanAssignRole(role); requireOwnerForClinicalRole(role); validateRole(role); checkProfessionalLimit(tenant, role, null, null, true);
        byte[] bytes = new byte[32]; new java.security.SecureRandom().nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        TeamInvitation invitation = new TeamInvitation(); invitation.setTenantId(tenant); invitation.setRole(role);
        invitation.setTokenHash(hashToken(rawToken)); invitation.setCreatedBy(TenantAccess.userId());
        invitation.setExpiresAt(Instant.now().plus(java.time.Duration.ofHours(72)));
        invitations.saveAndFlush(invitation);
        audit.log(tenant, TenantAccess.userId(), "TEAM_INVITATION_CREATED", "TEAM_INVITATION", invitation.getId(), Map.of("role", role));
        String base = frontendUrl == null ? "http://localhost:5174" : frontendUrl.replaceAll("/+$", "");
        String link = base + "/cadastro#convite=" + java.net.URLEncoder.encode(rawToken, java.nio.charset.StandardCharsets.UTF_8); // fragmento: não vai para logs/histórico de servidor
        Map<String,Object> result = new LinkedHashMap<>(); result.put("id", invitation.getId()); result.put("link", link);
        result.put("role", role); result.put("expiresAt", invitation.getExpiresAt()); result.put("uses", 1);
        return result;
    }

    @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'TEAM_READ')")
    @GetMapping("/invitations") @Transactional(readOnly = true)
    public List<Map<String,Object>> listInvitations() {
        UUID tenant = TenantAccess.tenantId(); scope.activate(tenant); if (soloMode(tenant)) return List.of();
        Instant now = Instant.now();
        return invitations.findAllByTenantIdAndUsedAtIsNullAndRevokedAtIsNullOrderByCreatedAtDesc(tenant).stream()
            .filter(i -> i.getExpiresAt().isAfter(now)).map(i -> Map.<String,Object>of("id",i.getId(),"role",i.getRole(),"createdAt",i.getCreatedAt(),"expiresAt",i.getExpiresAt())) .toList();
    }

    @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'TEAM_WRITE')")
    @DeleteMapping("/invitations/{id}") @Transactional
    public Map<String,String> revokeInvitation(@PathVariable UUID id) {
        planService.requireFeature("agenda", "Assinatura ativa");
        UUID tenant = TenantAccess.tenantId(); scope.activate(tenant); requireTeamMode(tenant);
        TeamInvitation invitation = invitations.findByIdAndTenantId(id,tenant).orElseThrow(() -> new NoSuchElementException("Convite não encontrado."));
        if (invitation.getUsedAt() != null) throw new IllegalArgumentException("Este convite já foi utilizado.");
        invitation.setRevokedAt(Instant.now()); invitations.save(invitation);
        return Map.of("mensagem","Convite revogado.");
    }

    private String hashToken(String value) {
        try { return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8))); }
        catch (java.security.NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }

    @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'TEAM_READ')")
    @GetMapping @Transactional(readOnly = true)
    public List<Map<String, Object>> list() {
        planService.requireFeature("agenda", "Assinatura ativa");
        UUID tenant = TenantAccess.tenantId(); scope.activate(tenant); if (soloMode(tenant)) return List.of();
        return users.findAllByTenantIdOrderByFullNameAsc(tenant).stream().filter(u -> ROLES.contains(u.getRole()))
            .map(this::view).toList();
    }

    @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'TEAM_WRITE')")
    @PostMapping @Transactional
    public Map<String, Object> create(@RequestBody @Valid MemberRequest request) {
        planService.requireFeature("agenda", "Assinatura ativa");
        UUID tenant = TenantAccess.tenantId(); scope.activate(tenant); requireTeamMode(tenant);
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String role = request.role().trim().toUpperCase(Locale.ROOT);
        if (users.findByEmailIgnoreCase(email).isPresent()) throw new IllegalArgumentException("E-mail já cadastrado.");
        requireCanAssignRole(role); requireOwnerForClinicalRole(role); validateRole(role); checkProfessionalLimit(tenant, role, request.specialtyCode(), null, false); validateCompensation(request);
        validateTemporaryPassword(request.password());
        AppUser user = new AppUser(); user.setTenantId(tenant); user.setFullName(request.fullName().trim());
        user.setEmail(email); user.setRole(role); user.setSpecialtyCode(blankToNull(request.specialtyCode()));
        user.setPasswordHash(encoder.encode(request.password())); applyCompensation(user, request);
        user.setMustChangePassword(true);
        // Criado direto pelo proprietário com senha temporária: e-mail já confirmado,
        // senão a pessoa ficaria travada sem link. Cadastro por convite confirma pelo e-mail.
        user.setEmailVerifiedAt(Instant.now());
        AppUser saved = users.saveAndFlush(user);
        audit.log(tenant, TenantAccess.userId(), "TEAM_MEMBER_CREATED", "APP_USER", saved.getId(), Map.of("role", role));
        return view(saved);
    }

    @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'TEAM_WRITE')")
    @PutMapping("/{id}") @Transactional
    public Map<String, Object> update(@PathVariable UUID id, @RequestBody @Valid MemberRequest request) {
        planService.requireFeature("agenda", "Assinatura ativa");
        UUID tenant = TenantAccess.tenantId(); scope.activate(tenant); requireTeamMode(tenant);
        AppUser user = users.findById(id).filter(u -> tenant.equals(u.getTenantId()) && ROLES.contains(u.getRole()))
            .orElseThrow(() -> new NoSuchElementException("Colaborador não encontrado."));
        String role = request.role().trim().toUpperCase(Locale.ROOT);
        boolean passwordChange = request.password() != null && !request.password().isBlank();
        if (!actorIsOwner() && Set.of("CLINIC_OWNER", "CLINIC_ADMIN").contains(user.getRole()) && (passwordChange || !role.equals(user.getRole())))
            throw new org.springframework.security.access.AccessDeniedException("Somente o proprietário pode redefinir a senha ou alterar o perfil de um administrador.");
        if (passwordChange) requireOwnerForClinicalRole(user.getRole());
        requireCanAssignRole(role); requireOwnerForClinicalRole(role); validateRole(role); checkProfessionalLimit(tenant, role, request.specialtyCode(), user.getId(), false); validateCompensation(request);
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        boolean emailChange = !email.equalsIgnoreCase(user.getEmail());
        if (emailChange) {
            if (users.findByEmailIgnoreCase(email).filter(other -> !other.getId().equals(user.getId())).isPresent())
                throw new IllegalArgumentException("E-mail já cadastrado para outro usuário.");
            user.setEmail(email);
            // Novo endereço NÃO herda o "verificado": sem provar posse da caixa
            // nova, a confirmação vira só enfeite. Sessões caem até confirmar.
            user.setEmailVerifiedAt(null);
            user.bumpAuthVersion();
            refreshTokens.findAllByUserIdAndRevokedAtIsNull(user.getId()).forEach(token -> token.setRevokedAt(Instant.now()));
        }
        user.setFullName(request.fullName().trim()); user.setRole(role);
        user.setSpecialtyCode(blankToNull(request.specialtyCode())); applyCompensation(user, request);
        if (passwordChange) {
            validateTemporaryPassword(request.password());
            user.setPasswordHash(encoder.encode(request.password()));
            refreshTokens.findAllByUserIdAndRevokedAtIsNull(user.getId()).forEach(token -> token.setRevokedAt(Instant.now()));
        }
        if (passwordChange) user.setMustChangePassword(true);
        AppUser saved = users.saveAndFlush(user);
        if (emailChange) authService.requestEmailConfirmation(saved);
        audit.log(tenant, TenantAccess.userId(), "TEAM_MEMBER_UPDATED", "APP_USER", saved.getId(),
            Map.of("role", role, "passwordReset", passwordChange, "emailChanged", emailChange));
        return view(saved);
    }

    @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'TEAM_WRITE')")
    @PatchMapping("/{id}/payroll-policy") @Transactional
    public Map<String, Object> payrollPolicy(@PathVariable UUID id, @RequestBody Map<String, String> request) {
        planService.requireFeature("folha", "Remuneração e repasse");
        UUID tenant = TenantAccess.tenantId(); scope.activate(tenant); requireTeamMode(tenant);
        AppUser user = users.findById(id).filter(u -> tenant.equals(u.getTenantId()) && ROLES.contains(u.getRole()))
            .orElseThrow(() -> new NoSuchElementException("Colaborador não encontrado."));
        if ("CLT".equals(user.getEmploymentType()))
            throw new IllegalArgumentException("A regra de faltas por hora é aplicável somente a prestadores de serviço.");
        String policy = request.get("payrollAbsencePolicy");
        if (policy == null || !PAYROLL_POLICIES.contains(policy))
            throw new IllegalArgumentException("Selecione uma regra de pagamento válida.");
        user.setPayrollAbsencePolicy(policy);
        return view(users.save(user));
    }

    @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'TEAM_WRITE')")
    @PatchMapping("/{id}/status") @Transactional
    public Map<String, Object> status(@PathVariable UUID id, @RequestBody(required = false) Map<String, Boolean> request) {
        planService.requireFeature("agenda", "Assinatura ativa");
        if (request == null || request.get("active") == null)
            throw new IllegalArgumentException("Informe o campo 'active' (true ou false).");
        UUID tenant = TenantAccess.tenantId(); scope.activate(tenant); requireTeamMode(tenant);
        AppUser user = users.findById(id).filter(u -> tenant.equals(u.getTenantId()) && ROLES.contains(u.getRole()))
            .orElseThrow(() -> new NoSuchElementException("Colaborador não encontrado."));
        requireCanManagePrivileged(user);
        if (user.getId().equals(TenantAccess.userId()) && Boolean.FALSE.equals(request.get("active")))
            throw new IllegalArgumentException("Você não pode desativar seu próprio acesso.");
        boolean activating=Boolean.TRUE.equals(request.get("active"));
        if (activating && !user.isActive()) requireOwnerForClinicalRole(user.getRole());
        if (!activating && user.isActive()) {
            Instant now = Instant.now();
            long future = appointments.findAllByTenantIdAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(tenant, now, now.plus(java.time.Duration.ofDays(3650)))
                .stream().filter(a -> user.getId().equals(a.getTherapistId()))
                .filter(a -> Set.of("SCHEDULED", "CONFIRMED", "IN_PROGRESS", "REQUESTED").contains(a.getStatus())).count();
            if (future > 0) throw new IllegalArgumentException("O colaborador possui " + future + " agendamento(s) futuro(s). Remarque ou cancele antes de desativar.");
        }
        if(activating){
            if(!user.isActive()) checkProfessionalLimit(tenant, user.getRole(), user.getSpecialtyCode(), user.getId(), false);
            boolean monthlyFixed="CLT".equals(user.getEmploymentType())||!"THERAPIST".equals(user.getRole());
            BigDecimal compensation=monthlyFixed?user.getMonthlySalary():user.getHourlyRate();
            if(compensation==null||compensation.signum()<=0)throw new IllegalArgumentException("Antes de ativar o colaborador, configure a remuneração no cadastro da equipe.");
            if("THERAPIST".equals(user.getRole())&&(user.getWorkStartTime()==null||user.getWorkEndTime()==null||user.getWorkDays()==null||user.getWorkDays().isBlank()))throw new IllegalArgumentException("Configure os dias e horários de atendimento antes de ativar o terapeuta.");
        }
        user.setActive(activating);
        if (!user.isActive()) refreshTokens.findAllByUserIdAndRevokedAtIsNull(user.getId()).forEach(token -> token.setRevokedAt(Instant.now()));
        audit.log(tenant, TenantAccess.userId(), activating ? "TEAM_MEMBER_ACTIVATED" : "TEAM_MEMBER_DEACTIVATED", "APP_USER", user.getId(), Map.of("role", user.getRole()));
        return view(user);
    }

    @org.springframework.security.access.prepost.PreAuthorize("hasRole('THERAPIST')")
    @GetMapping("/me/payroll") @Transactional(readOnly = true)
    public Map<String,Object> myPayroll(@RequestParam(required=false) LocalDate from,@RequestParam(required=false) LocalDate to) {
        UUID tenant=TenantAccess.tenantId();UUID userId=TenantAccess.userId();scope.activate(tenant);
        AppUser user=users.findByIdAndTenantId(userId,tenant).orElseThrow(()->new NoSuchElementException("Perfil não encontrado."));
        if(!"SERVICE_PROVIDER".equals(user.getEmploymentType()))throw new org.springframework.security.access.AccessDeniedException("O demonstrativo por atendimento está disponível para terapeutas PJ. O regime CLT possui salário fixo mensal.");
        LocalDate start=from==null?LocalDate.now(ZoneId.of("America/Sao_Paulo")).withDayOfMonth(1):from;
        LocalDate end=to==null?LocalDate.now(ZoneId.of("America/Sao_Paulo")):to;
        if(end.isBefore(start))throw new IllegalArgumentException("A data final deve ser igual ou posterior à inicial.");
        ZoneId zone=ZoneId.of("America/Sao_Paulo");Instant startInstant=start.atStartOfDay(zone).toInstant();Instant endInstant=end.plusDays(1).atStartOfDay(zone).toInstant();
        List<Appointment> own=appointments.findAllByTenantIdAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(tenant,startInstant,endInstant).stream().filter(a->userId.equals(a.getTherapistId())).toList();
        Set<String> scheduledStatuses=Set.of("SCHEDULED","CONFIRMED","IN_PROGRESS");long workedMinutes=minutesFor(own,Set.of("COMPLETED"));long scheduledMinutes=minutesFor(own,scheduledStatuses);long justifiedMinutes=minutesFor(own,Set.of("NO_SHOW_NOTICE"));long unjustifiedMinutes=minutesFor(own,Set.of("NO_SHOW"));
        // PJ terapeuta: horas pagáveis seguem a política de faltas configurada (ver switch abaixo).
        // Agendamentos futuros e cancelamentos nunca geram pagamento.
        String policy=Optional.ofNullable(user.getPayrollAbsencePolicy()).orElse("INTEGRAL");
        long payableMinutes=switch(policy){case "WITHOUT_ABSENCES"->workedMinutes;case "WITHOUT_JUSTIFIED_ABSENCES"->workedMinutes+unjustifiedMinutes;default->workedMinutes+justifiedMinutes+unjustifiedMinutes;};
        BigDecimal hourly=user.getHourlyRate()==null?BigDecimal.ZERO:user.getHourlyRate();BigDecimal payable=BigDecimal.valueOf(payableMinutes).divide(BigDecimal.valueOf(60),6, RoundingMode.HALF_UP).multiply(hourly).setScale(2,RoundingMode.HALF_UP);
        Map<String,Object> result=new LinkedHashMap<>();result.put("from",start);result.put("to",end);result.put("employmentType",user.getEmploymentType());result.put("completedAppointments",own.stream().filter(a->"COMPLETED".equals(a.getStatus())).count());result.put("scheduledAppointments",own.stream().filter(a->scheduledStatuses.contains(a.getStatus())).count());result.put("absenceWithNotice",own.stream().filter(a->"NO_SHOW_NOTICE".equals(a.getStatus())).count());result.put("absenceWithoutNotice",own.stream().filter(a->"NO_SHOW".equals(a.getStatus())).count());result.put("workedHours",hours(workedMinutes));result.put("scheduledHours",hours(scheduledMinutes));result.put("absenceWithNoticeHours",hours(justifiedMinutes));result.put("absenceWithoutNoticeHours",hours(unjustifiedMinutes));result.put("payableHours",hours(payableMinutes));result.put("hourlyRate",hourly);result.put("payrollAbsencePolicy",policy);result.put("payableAmount",payable);result.put("configured",hourly.signum()>0);result.put("message",hourly.signum()>0?switch(policy){case "WITHOUT_ABSENCES"->"Estimativa: somente atendimentos concluídos × tarifa por hora; faltas não são pagas.";case "WITHOUT_JUSTIFIED_ABSENCES"->"Estimativa: concluídos e faltas injustificadas × tarifa por hora; faltas justificadas não são pagas.";default->"Estimativa integral: concluídos e faltas (justificadas e injustificadas) × tarifa por hora.";}:"A remuneração ainda não foi configurada pelo proprietário/administrador da clínica.");return result;
    }
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('THERAPIST')")
    @GetMapping("/me/calendar") @Transactional(readOnly = true)
    public Map<String,Object> myCalendar(@RequestParam(required=false) String month) {
        UUID tenant=TenantAccess.tenantId(); UUID userId=TenantAccess.userId(); scope.activate(tenant);
        AppUser user=users.findByIdAndTenantId(userId,tenant).orElseThrow(()->new NoSuchElementException("Perfil não encontrado."));
        YearMonth selected; try { selected=month==null||month.isBlank()?YearMonth.now(ZoneId.of("America/Sao_Paulo")):YearMonth.parse(month); }
        catch(RuntimeException ex){throw new IllegalArgumentException("Informe o mês no formato AAAA-MM.");}
        LocalDate first=selected.atDay(1); LocalDate last=selected.plusMonths(1).atDay(1);
        ZoneId zone=ZoneId.of("America/Sao_Paulo");
        Instant from=first.atStartOfDay(zone).toInstant(); Instant to=last.atStartOfDay(zone).toInstant();
        List<Appointment> own=appointments.findAllByTenantIdAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(tenant,from,to)
            .stream().filter(a->userId.equals(a.getTherapistId()))
            .filter(a->!Set.of("CANCELED","CANCELED_BY_PROFESSIONAL").contains(a.getStatus())).toList();
        Map<UUID,Patient> patientCache=new HashMap<>();
        own.forEach(a->patientCache.computeIfAbsent(a.getPatientId(),id->patients.findByIdAndTenantId(id,tenant).orElse(null)));
        Set<String> workingDays=user.getWorkDays()==null||user.getWorkDays().isBlank()
            ?Set.of("MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY")
            :new HashSet<>(Arrays.asList(user.getWorkDays().split(",")));
        LocalTime workStart=user.getWorkStartTime()==null?LocalTime.of(9,0):user.getWorkStartTime();
        LocalTime workEnd=user.getWorkEndTime()==null?LocalTime.of(18,0):user.getWorkEndTime();
        Instant now=Instant.now(); List<Map<String,Object>> days=new ArrayList<>();
        for(LocalDate day=first;day.isBefore(last);day=day.plusDays(1)){
            List<Map<String,Object>> slots=new ArrayList<>();
            if(workingDays.contains(day.getDayOfWeek().name())&&workEnd.isAfter(workStart)){
                int startMinute=workStart.toSecondOfDay()/60; int endMinute=workEnd.toSecondOfDay()/60;
                for(int minute=startMinute;minute+60<=endMinute;minute+=60){
                    LocalTime time=LocalTime.of(minute/60,minute%60);
                    Instant slotStart=day.atTime(time).atZone(zone).toInstant(); Instant slotEnd=day.atTime(time.plusMinutes(60)).atZone(zone).toInstant();
                    Appointment appointment=own.stream().filter(a->a.getStartsAt().isBefore(slotEnd)&&a.getEndsAt().isAfter(slotStart)).findFirst().orElse(null);
                    boolean occupied=appointment!=null; boolean available=!occupied&&slotStart.isAfter(now);
                    Map<String,Object> slot=new LinkedHashMap<>(); slot.put("time",time.toString()); slot.put("startsAt",slotStart); slot.put("endsAt",slotEnd);
                    slot.put("available",available); slot.put("occupied",occupied);
                    if(appointment!=null){
                        Patient patient=patientCache.get(appointment.getPatientId());
                        slot.put("appointmentId",appointment.getId()); slot.put("patientId",appointment.getPatientId());
                        slot.put("patientName",patient==null?"Paciente":(patient.getSocialName()==null||patient.getSocialName().isBlank()?patient.getFullName():patient.getSocialName()));
                        slot.put("status",appointment.getStatus()); slot.put("title",appointment.getTitle());
                        slot.put("appointmentTime",appointment.getStartsAt().atZone(zone).toLocalTime().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")));
                    }
                    slots.add(slot);
                }
            }
            Map<String,Object> dayView=new LinkedHashMap<>(); dayView.put("date",day); dayView.put("available",slots.stream().anyMatch(slot->Boolean.TRUE.equals(slot.get("available"))));
            dayView.put("workingDay",!slots.isEmpty()); dayView.put("slots",slots); days.add(dayView);
        }
        Map<String,Object> result=new LinkedHashMap<>(); result.put("month",selected.toString()); result.put("days",days); return result;
    }

    private long minutesFor(List<Appointment> items,Set<String> statuses){return items.stream().filter(a->statuses.contains(a.getStatus())).mapToLong(a->Math.max(0,java.time.Duration.between(a.getStartsAt(),a.getEndsAt()).toMinutes())).sum();}
    private BigDecimal hours(long minutes){return BigDecimal.valueOf(minutes).divide(BigDecimal.valueOf(60),2,RoundingMode.HALF_UP);}

    private void validateRole(String role) {
        if (!ROLES.contains(role)) throw new IllegalArgumentException("Perfil de acesso inválido.");
    }
    private void validateCompensation(MemberRequest request) {
        String employmentType = request.employmentType();
        if (employmentType == null || !EMPLOYMENT_TYPES.contains(employmentType)) throw new IllegalArgumentException("Selecione CLT ou Prestador de serviço.");
        if ("CLT".equals(employmentType)) {
            if (request.monthlySalary() == null || request.monthlySalary().signum() <= 0)
                throw new IllegalArgumentException("Informe o salário mensal fixo do colaborador CLT.");
            if (request.workDays() == null || request.workDays().isEmpty())
                throw new IllegalArgumentException("Selecione ao menos um dia de trabalho para o colaborador CLT.");
            Set<String> validDays = Set.of("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY");
            if (!validDays.containsAll(request.workDays())) throw new IllegalArgumentException("Há um dia da semana inválido na jornada CLT.");
            if (request.workStartTime() == null || request.workEndTime() == null || !request.workEndTime().isAfter(request.workStartTime()))
                throw new IllegalArgumentException("Informe um horário de início e fim válido para a jornada CLT.");
        }
        if ("SERVICE_PROVIDER".equals(employmentType)) {
            if ("THERAPIST".equals(request.role())) {
                if (request.hourlyRate() == null || request.hourlyRate().signum() <= 0)
                    throw new IllegalArgumentException("Informe o valor da hora do terapeuta prestador de serviço.");
                validateTherapistSchedule(request);
            } else if (request.monthlySalary() == null || request.monthlySalary().signum() <= 0) {
                throw new IllegalArgumentException("Informe o valor bruto mensal do prestador que não realiza atendimentos.");
            }
        }
    }
    private void validateTherapistSchedule(MemberRequest request) {
        Set<String> validDays=Set.of("MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY");
        if(request.workDays()==null||request.workDays().isEmpty()||!validDays.containsAll(request.workDays()))throw new IllegalArgumentException("Selecione os dias em que o terapeuta prestador atende.");
        if(request.workStartTime()==null||request.workEndTime()==null||!request.workEndTime().isAfter(request.workStartTime()))throw new IllegalArgumentException("Informe o início e o fim da disponibilidade do terapeuta.");
    }
    private void applyCompensation(AppUser user, MemberRequest request) {
        user.setEmploymentType(request.employmentType());
        boolean monthlyFixed = "CLT".equals(request.employmentType()) || !"THERAPIST".equals(request.role());
        user.setMonthlySalary(monthlyFixed ? request.monthlySalary() : null);
        user.setHourlyRate(!monthlyFixed ? request.hourlyRate() : null);
        if ("CLT".equals(request.employmentType()) || "THERAPIST".equals(request.role())) {
            List<String> days=request.workDays()==null||request.workDays().isEmpty()?List.of("MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY"):request.workDays();
            user.setWorkDays(String.join(",", days));
            user.setWorkStartTime(request.workStartTime()==null?LocalTime.of(9,0):request.workStartTime());
            user.setWorkEndTime(request.workEndTime()==null?LocalTime.of(18,0):request.workEndTime());
            // As faltas CLT são registradas individualmente na Agenda (NO_SHOW / NO_SHOW_NOTICE).
            // Os campos legados permanecem apenas para compatibilidade com registros anteriores.
            user.setCltAbsenceCount(0);
            user.setCltAbsenceMonth(null);
        } else {
            user.setWorkDays(null); user.setWorkStartTime(null); user.setWorkEndTime(null);
            user.setCltAbsenceCount(0); user.setCltAbsenceMonth(null);
        }
    }
    private String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private boolean isProfessional(String role, String specialtyCode) {
        return "THERAPIST".equals(role)
            || (("STAFF".equals(role) || "CLINIC_OWNER".equals(role)) && specialtyCode != null && !specialtyCode.isBlank());
    }

    private void checkProfessionalLimit(UUID tenant, String role, String specialtyCode, UUID excludedUser, boolean countPendingInvitations) {
        jdbc.queryForObject("select pg_advisory_xact_lock(hashtext(?))", Object.class, tenant + ":team");
        Subscription subscription = subscriptions.findFirstByTenantIdOrderByCreatedAtDesc(tenant).orElseThrow();
        Plan plan = plans.findById(subscription.getPlanId()).orElseThrow();
        // maxUsers: todos os colaboradores ativos/pendentes, não só profissionais.
        if (excludedUser == null && plan.getMaxUsers() != null) {
            long currentUsers = users.findAllByTenantIdOrderByFullNameAsc(tenant).stream()
                .filter(u -> ROLES.contains(u.getRole())).count();
            long pendingInvitations = invitations.findAllByTenantIdAndUsedAtIsNullAndRevokedAtIsNullOrderByCreatedAtDesc(tenant).stream()
                .filter(i -> i.getExpiresAt().isAfter(Instant.now())).count();
            if (currentUsers + pendingInvitations >= plan.getMaxUsers())
                throw new IllegalArgumentException("Limite de usuários do plano atingido (" + plan.getMaxUsers() + "). Faça upgrade para adicionar outro colaborador.");
        }
        if (!isProfessional(role, specialtyCode) && !(countPendingInvitations && "THERAPIST".equals(role))) return;
        long activeProfessionals = users.findAllByTenantIdOrderByFullNameAsc(tenant).stream()
            .filter(AppUser::isActive)
            .filter(u -> excludedUser == null || !excludedUser.equals(u.getId()))
            .filter(u -> isProfessional(u.getRole(), u.getSpecialtyCode())).count();
        long pendingProfessionalInvitations = countPendingInvitations
            ? invitations.findAllByTenantIdAndUsedAtIsNullAndRevokedAtIsNullOrderByCreatedAtDesc(tenant).stream()
                .filter(i -> i.getExpiresAt().isAfter(Instant.now()))
                .filter(i -> "THERAPIST".equals(i.getRole())).count()
            : 0;
        if (activeProfessionals + pendingProfessionalInvitations >= plan.getMaxProfessionals())
            throw new IllegalArgumentException("Limite de profissionais do plano atingido (" + plan.getMaxProfessionals() + "). Faça upgrade para adicionar outro profissional.");
    }
    private Map<String, Object> view(AppUser user) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", user.getId()); result.put("fullName", user.getFullName()); result.put("email", user.getEmail());
        result.put("role", user.getRole()); result.put("specialtyCode", user.getSpecialtyCode() == null ? "" : user.getSpecialtyCode());
        result.put("active", user.isActive()); result.put("employmentType", user.getEmploymentType());
        boolean canPayroll = Set.of("CLINIC_OWNER","CLINIC_ADMIN","SUPER_ADMIN").contains(TenantAccess.principal().role());
        result.put("monthlySalary", canPayroll ? user.getMonthlySalary() : null);
        result.put("hourlyRate", canPayroll ? user.getHourlyRate() : null);
        result.put("payrollAbsencePolicy", Optional.ofNullable(user.getPayrollAbsencePolicy()).orElse("INTEGRAL"));
        result.put("cltAbsenceCount", Optional.ofNullable(user.getCltAbsenceCount()).orElse(0));
        result.put("cltAbsenceMonth", user.getCltAbsenceMonth());
        result.put("workDays", user.getWorkDays() == null || user.getWorkDays().isBlank() ? List.of() : Arrays.asList(user.getWorkDays().split(",")));
        result.put("workStartTime", user.getWorkStartTime() == null ? null : user.getWorkStartTime().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")));
        result.put("workEndTime", user.getWorkEndTime() == null ? null : user.getWorkEndTime().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")));
        return result;
    }
}
