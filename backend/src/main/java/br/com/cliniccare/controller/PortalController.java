package br.com.cliniccare.controller;

import br.com.cliniccare.domain.*; import br.com.cliniccare.repository.*; import br.com.cliniccare.dto.AuthDtos.AuthResponse; import br.com.cliniccare.security.AuthPrincipal; import br.com.cliniccare.tenant.*;
import org.springframework.transaction.annotation.Transactional; import org.springframework.beans.factory.annotation.Value; import org.springframework.core.io.*; import org.springframework.http.*; import java.nio.file.*; import org.springframework.web.bind.annotation.*; import jakarta.validation.Valid; import jakarta.validation.constraints.NotBlank; import jakarta.validation.constraints.NotNull; import java.time.*; import java.util.*;
@RestController @RequestMapping("/api/portal")
public class PortalController {
 private final PatientRepository patients;private final AppointmentRepository appointments;private final ClinicalRecordRepository records;private final FinancialEntryRepository finances;private final AppUserRepository users;private final TenantScope scope;private final ClinicalAttachmentRepository attachments;private final Path uploads;private final br.com.cliniccare.service.TenantPlanService planService;private final PatientPortalMembershipRepository memberships;private final TenantRepository tenants;private final br.com.cliniccare.service.AuthService authService;private final br.com.cliniccare.service.ConsentService consentService;private final org.springframework.jdbc.core.JdbcTemplate jdbc;private final PatientPortalLinkCodeRepository portalLinkCodes;private final NotificationRepository notifications;
 public PortalController(PatientRepository p,AppointmentRepository a,ClinicalRecordRepository c,FinancialEntryRepository f,AppUserRepository u,TenantScope s,ClinicalAttachmentRepository at,@Value("${app.uploads-dir}") String dir,br.com.cliniccare.service.TenantPlanService ps,PatientPortalMembershipRepository memberships,TenantRepository tenants,br.com.cliniccare.service.AuthService authService,br.com.cliniccare.service.ConsentService consentService,org.springframework.jdbc.core.JdbcTemplate jdbc,PatientPortalLinkCodeRepository portalLinkCodes,NotificationRepository notifications){patients=p;appointments=a;records=c;finances=f;users=u;scope=s;attachments=at;uploads=Paths.get(dir).toAbsolutePath().normalize();planService=ps;this.memberships=memberships;this.tenants=tenants;this.authService=authService;this.consentService=consentService;this.jdbc=jdbc;this.portalLinkCodes=portalLinkCodes;this.notifications=notifications;}
 public record AppointmentRequest(@NotBlank String therapistId,@NotBlank String startsAt,@NotBlank String endsAt){}
 public record LinkClinicRequest(@NotBlank @jakarta.validation.constraints.Size(max=256) String code){}
 private UUID patientId(){planService.requireFeature("portal","Portal do paciente");AuthPrincipal p=TenantAccess.principal();if(!"PATIENT".equals(p.role())||p.patientId()==null)throw new org.springframework.security.access.AccessDeniedException("Acesso exclusivo do portal do paciente.");return p.patientId();}
 @GetMapping("/clinics") @Transactional(readOnly=true) public List<Map<String,Object>> clinics(){
  UUID userId=TenantAccess.userId();UUID currentTenant=TenantAccess.tenantId();patientId();scope.activateForUser(currentTenant,userId);
  List<Map<String,Object>> result=new ArrayList<>();
  for(PatientPortalMembership link:memberships.findAllByUserIdOrderByCreatedAtAsc(userId)){
   Tenant tenant=tenants.findById(link.getTenantId()).orElse(null);if(tenant==null||!"ACTIVE".equals(tenant.getStatus())||!planService.hasFeatureForTenant(tenant.getId(),"portal"))continue;
   Map<String,Object> item=new LinkedHashMap<>();item.put("tenantId",tenant.getId());item.put("clinicName",tenant.getName());item.put("patientId",link.getPatientId());item.put("current",tenant.getId().equals(currentTenant));result.add(item);
  }
  result.sort(Comparator.comparing(item->String.valueOf(item.get("clinicName")),String.CASE_INSENSITIVE_ORDER));return result;
 }
 @GetMapping("/available-clinics") @Transactional(readOnly=true) public List<Map<String,Object>> availableClinics(){patientId();return List.of();}
 @PostMapping("/clinics/link") @Transactional public Map<String,Object> linkClinic(@Valid @RequestBody LinkClinicRequest request){
  UUID currentPatient=patientId();
  AuthPrincipal principal=TenantAccess.principal();
  String hash=hashPortalCode(request.code().trim());authService.recordAttempt("portal-link",hash,10,15*60*1000L);authService.recordAttempt("portal-link-user",principal.userId().toString(),10,15*60*1000L);scope.activatePortalCodeLookup(hash);
  PatientPortalLinkCode code=portalLinkCodes.findByTokenHashAndUsedAtIsNullAndRevokedAtIsNull(hash)
   .orElseThrow(()->new IllegalArgumentException("Código inválido, expirado ou já utilizado. Solicite outro à clínica."));
  if(code.getExpiresAt().isBefore(Instant.now()))throw new IllegalArgumentException("Este código expirou. Solicite outro à clínica.");
  UUID tenantId=code.getTenantId();scope.activate(tenantId);
  Tenant target=tenants.findById(tenantId).orElseThrow(()->new NoSuchElementException("Clínica não encontrada."));
  if(!"ACTIVE".equals(target.getStatus())||!planService.hasFeatureForTenant(tenantId,"portal"))throw new IllegalArgumentException("O portal não está disponível nesta clínica.");
  Patient patient=patients.findByIdAndTenantId(code.getPatientId(),tenantId).orElseThrow(()->new NoSuchElementException("Paciente não encontrado."));
  if(!"ACTIVE".equals(patient.getStatus()))throw new IllegalArgumentException("O cadastro de paciente está inativo.");
  PatientPortalMembership existing=memberships.findByTenantIdAndPatientId(tenantId,patient.getId()).orElse(null);
  if(existing!=null&&!existing.getUserId().equals(principal.userId()))throw new IllegalArgumentException("Este paciente já está associado a outra conta do portal. A clínica precisa revisar o vínculo.");
  scope.activateForUser(tenantId,principal.userId());
  if(existing==null){PatientPortalMembership membership=new PatientPortalMembership();membership.setTenantId(tenantId);membership.setPatientId(patient.getId());membership.setUserId(principal.userId());memberships.save(membership);}
  code.setUsedAt(Instant.now());portalLinkCodes.save(code);
  return Map.of("tenantId",tenantId,"clinicName",target.getName(),"patientId",patient.getId(),"message","Clínica vinculada com sucesso. Use a opção de alternar clínica para acessar este prontuário.");
 }
 private String hashPortalCode(String value){try{return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));}catch(java.security.NoSuchAlgorithmException ex){throw new IllegalStateException(ex);}}

 @PostMapping("/clinics/{tenantId}/switch") public AuthResponse switchClinic(@PathVariable UUID tenantId,jakarta.servlet.http.HttpServletRequest request,jakarta.servlet.http.HttpServletResponse response){return br.com.cliniccare.config.RefreshCookie.set(request,response,authService.switchPortalClinic(TenantAccess.userId(),tenantId));}
 @GetMapping("/profile") @Transactional(readOnly=true) public Map<String,Object> profile(){UUID t=TenantAccess.tenantId();scope.activate(t);Patient p=patients.findByIdAndTenantId(patientId(),t).orElseThrow(()->new NoSuchElementException("Paciente não encontrado."));Map<String,Object> view=new LinkedHashMap<>();view.put("id",p.getId());view.put("fullName",p.getFullName());view.put("socialName",p.getSocialName());view.put("email",p.getEmail());view.put("phone",p.getPhone());view.put("birthDate",p.getBirthDate());view.put("address",p.getAddress());view.put("status",p.getStatus());return view;}
 @GetMapping("/appointments") @Transactional public List<Map<String,Object>> appointments(){UUID t=TenantAccess.tenantId();scope.activate(t);UUID pid=patientId();expireStaleRequests(t);return appointments.findAllByTenantIdAndPatientIdOrderByStartsAtAsc(t,pid).stream().map(a->{Map<String,Object> view=new LinkedHashMap<>();view.put("id",a.getId());view.put("title",a.getTitle());view.put("startsAt",a.getStartsAt());view.put("endsAt",a.getEndsAt());view.put("status",a.getStatus());view.put("room",a.getRoom());return view;}).toList();}
 @GetMapping("/records") @Transactional(readOnly=true) public List<ClinicalRecord> records(){UUID t=TenantAccess.tenantId();scope.activate(t);return records.findAllByTenantIdAndPatientIdOrderByCreatedAtDesc(t,patientId()).stream().filter(r->"SIGNED".equals(r.getStatus())).toList();}
 @GetMapping("/payments") @Transactional(readOnly=true) public List<Map<String,Object>> payments(){UUID t=TenantAccess.tenantId();scope.activate(t);UUID pid=patientId();return finances.findAllByTenantIdAndEntryType(t,"INCOME").stream().filter(f->pid.equals(f.getPatientId())&&!"CANCELED".equals(f.getStatus())).map(f->{Map<String,Object> view=new LinkedHashMap<>();view.put("id",f.getId());view.put("description",f.getDescription());view.put("amount",f.getAmount());view.put("dueDate",f.getDueDate());view.put("paidAt",f.getPaidAt());view.put("status",f.getStatus());view.put("paymentMethod",f.getPaymentMethod());return view;}).toList();}

 @GetMapping("/professionals") @Transactional(readOnly=true) public List<Map<String,Object>> professionals(){planService.requireFeature("portal","Portal do paciente");if(!"PATIENT".equals(TenantAccess.principal().role()))throw new org.springframework.security.access.AccessDeniedException("Acesso exclusivo do portal do paciente.");UUID t=TenantAccess.tenantId();scope.activate(t);boolean solo=isSoloTenant(t);return users.findAllByTenantIdOrderByFullNameAsc(t).stream().filter(u->isProvider(u,t,solo)).map(u->Map.<String,Object>of("id",u.getId(),"fullName",u.getFullName(),"specialtyCode",u.getSpecialtyCode()==null?"":u.getSpecialtyCode())).toList();}
 @GetMapping("/professionals/{therapistId}/availability") @Transactional
 public Map<String,Object> availability(@PathVariable UUID therapistId,@RequestParam String month){
  UUID t=TenantAccess.tenantId();scope.activate(t);patientId();expireStaleRequests(t);
  boolean solo=isSoloTenant(t);AppUser professional=users.findById(therapistId).filter(u->isProvider(u,t,solo)).orElseThrow(()->new IllegalArgumentException("Profissional indisponível."));
  YearMonth selected;try{selected=YearMonth.parse(month);}catch(RuntimeException ex){throw new IllegalArgumentException("Informe o mês no formato AAAA-MM.");}
  ZoneId zone=ZoneId.of("America/Sao_Paulo");Instant from=selected.atDay(1).atStartOfDay(zone).toInstant().minus(Duration.ofDays(1));Instant to=selected.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant();
  List<Appointment> existing=appointments.findAllByTenantIdAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(t,from,to).stream().filter(a->therapistId.equals(a.getTherapistId())).filter(a->!Set.of("CANCELED","CANCELED_BY_PROFESSIONAL","NO_SHOW","NO_SHOW_NOTICE").contains(a.getStatus())).toList();
  Set<String> workDays=professional.getWorkDays()==null||professional.getWorkDays().isBlank()?Set.of("MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY"):new HashSet<>(Arrays.asList(professional.getWorkDays().split(",")));
  LocalTime startTime=professional.getWorkStartTime()==null?LocalTime.of(9,0):professional.getWorkStartTime();LocalTime endTime=professional.getWorkEndTime()==null?LocalTime.of(18,0):professional.getWorkEndTime();
  List<Map<String,Object>> days=new ArrayList<>();Instant now=Instant.now();
  for(LocalDate date=selected.atDay(1);!date.isAfter(selected.atEndOfMonth());date=date.plusDays(1)){
   List<Map<String,Object>> slots=new ArrayList<>();
   if(workDays.contains(date.getDayOfWeek().name())){
    int startMinute=startTime.toSecondOfDay()/60;int endMinute=endTime.toSecondOfDay()/60;
    for(int minute=startMinute;minute+60<=endMinute;minute+=60){
     LocalTime slotTime=LocalTime.of(minute/60,minute%60);LocalDateTime cursor=LocalDateTime.of(date,slotTime);LocalDateTime finish=cursor.plusMinutes(60);
     Instant slotStart=cursor.atZone(zone).toInstant();Instant slotEnd=finish.atZone(zone).toInstant();
     boolean future=slotStart.isAfter(now);boolean busy=existing.stream().anyMatch(a->a.getStartsAt().isBefore(slotEnd)&&a.getEndsAt().isAfter(slotStart));boolean available=future&&!busy;
     Map<String,Object> slot=new LinkedHashMap<>();slot.put("time",slotTime.toString());slot.put("startsAt",slotStart);slot.put("endsAt",slotEnd);slot.put("available",available);slots.add(slot);
    }
   }
   boolean availableDay=slots.stream().anyMatch(slot->Boolean.TRUE.equals(slot.get("available")));
   days.add(Map.of("date",date,"available",availableDay,"slots",slots));
  }
  return Map.of("therapistId",professional.getId(),"month",selected.toString(),"days",days);
 }
 private boolean isSoloTenant(UUID tenantId){return tenants.findById(tenantId).map(Tenant::isSoloMode).orElse(false);}
 private boolean isProvider(AppUser user,UUID tenantId,boolean solo){
  if(!user.isActive()||!tenantId.equals(user.getTenantId()))return false;
  String role=user.getRole();boolean hasSpecialty=user.getSpecialtyCode()!=null&&!user.getSpecialtyCode().isBlank();
  return "THERAPIST".equals(role)||(("STAFF".equals(role)||"CLINIC_OWNER".equals(role))&&hasSpecialty);
 }
 private boolean scheduledSlot(AppUser professional,Instant start,Instant end){
  ZoneId zone=ZoneId.of("America/Sao_Paulo");LocalDateTime localStart=LocalDateTime.ofInstant(start,zone);LocalDateTime localEnd=LocalDateTime.ofInstant(end,zone);
  Set<String> workDays=professional.getWorkDays()==null||professional.getWorkDays().isBlank()?Set.of("MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY"):new HashSet<>(Arrays.asList(professional.getWorkDays().split(",")));
  LocalTime from=professional.getWorkStartTime()==null?LocalTime.of(9,0):professional.getWorkStartTime();LocalTime to=professional.getWorkEndTime()==null?LocalTime.of(18,0):professional.getWorkEndTime();
  if(localStart.getSecond()!=0||localStart.getNano()!=0||localEnd.getSecond()!=0||localEnd.getNano()!=0)return false;long offsetMinutes=Duration.between(from,localStart.toLocalTime()).toMinutes();
  return localStart.toLocalDate().equals(localEnd.toLocalDate())&&workDays.contains(localStart.getDayOfWeek().name())&&offsetMinutes>=0&&offsetMinutes%60==0&&localEnd.equals(localStart.plusMinutes(60))&&!localStart.toLocalTime().isBefore(from)&&!localEnd.toLocalTime().isAfter(to);
 }
 @GetMapping("/records/{recordId}/attachments") @Transactional(readOnly=true) public List<Map<String,Object>> recordAttachments(@PathVariable UUID recordId){UUID t=TenantAccess.tenantId();scope.activate(t);ClinicalRecord r=records.findByIdAndTenantId(recordId,t).filter(x->patientId().equals(x.getPatientId())&&"SIGNED".equals(x.getStatus())).orElseThrow(()->new NoSuchElementException("Documento não disponível."));return attachments.findAllByTenantIdAndClinicalRecordIdOrderByCreatedAtDesc(t,r.getId()).stream().map(a->Map.<String,Object>of("id",a.getId(),"originalName",a.getOriginalName(),"contentType",a.getContentType(),"sizeBytes",a.getSizeBytes())).toList();}
 @GetMapping("/documents/{attachmentId}/download") @Transactional(readOnly=true) public ResponseEntity<Resource> downloadDocument(@PathVariable UUID attachmentId) throws Exception {UUID t=TenantAccess.tenantId();scope.activate(t);ClinicalAttachment a=attachments.findByIdAndTenantId(attachmentId,t).orElseThrow(()->new NoSuchElementException("Documento não encontrado."));ClinicalRecord r=records.findByIdAndTenantId(a.getClinicalRecordId(),t).filter(x->patientId().equals(x.getPatientId())&&"SIGNED".equals(x.getStatus())).orElseThrow(()->new NoSuchElementException("Documento não disponível."));Path path=Paths.get(a.getStoragePath()).toAbsolutePath().normalize();if(!path.startsWith(uploads)||!Files.exists(path))throw new NoSuchElementException("Arquivo não encontrado.");Resource resource=new UrlResource(path.toUri());return ResponseEntity.ok().contentType(MediaType.parseMediaType(a.getContentType())).header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(a.getOriginalName()).build().toString()).body(resource);}
 @PostMapping("/appointment-requests") @Transactional public Appointment requestAppointment(@Valid @RequestBody AppointmentRequest body){UUID patientId=patientId();UUID t=TenantAccess.tenantId();scope.activate(t);UUID therapist;Instant start;Instant end;try{therapist=UUID.fromString(body.therapistId());start=Instant.parse(body.startsAt());end=Instant.parse(body.endsAt());}catch(RuntimeException ex){throw new IllegalArgumentException("Informe um profissional e horários válidos para solicitar o atendimento.");}if(!end.isAfter(start)||start.isBefore(Instant.now()))throw new IllegalArgumentException("Selecione um horário futuro válido.");expireStaleRequests(t);long pending=appointments.findAllByTenantIdAndPatientIdOrderByStartsAtAsc(t,patientId).stream().filter(a->"REQUESTED".equals(a.getStatus())&&a.getStartsAt().isAfter(Instant.now())).count();if(pending>=3)throw new IllegalArgumentException("Você já possui 3 solicitações aguardando confirmação. Aguarde a clínica responder antes de solicitar outro horário.");boolean solo=isSoloTenant(t);AppUser professional=users.findById(therapist).filter(u->isProvider(u,t,solo)).orElseThrow(()->new IllegalArgumentException("Profissional indisponível."));if(!scheduledSlot(professional,start,end))throw new IllegalArgumentException("Este horário não faz parte da disponibilidade do profissional. Escolha um horário verde no calendário.");if(appointments.countConflicts(t,therapist,start,end,null)>0)throw new IllegalArgumentException("O horário selecionado não está disponível.");UUID pid=patientId;if(appointments.countPatientConflicts(t,pid,start,end,null)>0)throw new IllegalArgumentException("Você já possui atendimento neste horário.");Appointment a=new Appointment();a.setTenantId(t);a.setPatientId(pid);a.setTherapistId(professional.getId());a.setStartsAt(start);a.setEndsAt(end);a.setTitle("Solicitação de atendimento");a.setDescription("Solicitado pelo portal do paciente.");a.setStatus("REQUESTED");Appointment saved=appointments.save(a); // Vínculo paciente-profissional só após a clínica confirmar o atendimento.
  String when=start.atZone(ZoneId.of("America/Sao_Paulo")).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm"));
  List<AppUser> recipients=users.findAllByTenantIdOrderByFullNameAsc(t).stream().filter(u->u.isActive()&&Set.of("CLINIC_OWNER","CLINIC_ADMIN","COORDINATOR","RECEPTIONIST").contains(u.getRole())).toList();
  for(AppUser recipient:recipients){Notification notice=new Notification();notice.setTenantId(t);notice.setUserId(recipient.getId());notice.setTitle("Nova solicitação de atendimento");notice.setMessage("Um paciente solicitou um horário para "+when+". Revise a agenda e confirme ou entre em contato.");notice.setNotificationType("APPOINTMENT_REQUEST");notice.setChannel("IN_APP");notice.setScheduledFor(Instant.now());notice.setSentAt(Instant.now());notifications.save(notice);}
  return saved;}
 private void expireStaleRequests(UUID tenant){jdbc.update("UPDATE appointments SET status='CANCELED',updated_at=now() WHERE tenant_id=? AND status='REQUESTED' AND created_at < now() - interval '48 hours'",tenant);}
}
