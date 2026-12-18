package br.com.cliniccare.controller;

import br.com.cliniccare.domain.*; import br.com.cliniccare.repository.*; import br.com.cliniccare.tenant.*;
import com.fasterxml.jackson.databind.JsonNode; import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import jakarta.validation.constraints.*; import org.springframework.transaction.annotation.Transactional; import org.springframework.web.bind.annotation.*;
import java.time.*; import java.util.*;
import org.springframework.security.access.prepost.PreAuthorize;

@RestController @RequestMapping("/api/patients")
public class PatientController {
 private final PatientRepository patients; private final SubscriptionRepository subs; private final PlanRepository plans; private final TenantScope scope; private final AppUserRepository users; private final org.springframework.security.crypto.password.PasswordEncoder encoder; private final br.com.cliniccare.service.AuditService audit; private final br.com.cliniccare.service.ConsentService consentService; private final br.com.cliniccare.service.TenantPlanService planService; private final RefreshTokenRepository refreshTokens; private final br.com.cliniccare.service.TherapistAccessService therapistAccess; private final PatientPortalMembershipRepository portalMemberships; private final br.com.cliniccare.repository.PatientPortalLinkCodeRepository portalLinkCodes; private final AppointmentRepository appointments; private final ClinicalRecordRepository clinicalRecords; private final FinancialEntryRepository financialEntries; private final ClinicalAttachmentRepository clinicalAttachments; private final org.springframework.jdbc.core.JdbcTemplate jdbc;
 public PatientController(PatientRepository p,SubscriptionRepository s,PlanRepository pl,TenantScope sc,AppUserRepository u,org.springframework.security.crypto.password.PasswordEncoder e,br.com.cliniccare.service.AuditService au,br.com.cliniccare.service.ConsentService cs,br.com.cliniccare.service.TenantPlanService ps,RefreshTokenRepository rt,br.com.cliniccare.service.TherapistAccessService tas,PatientPortalMembershipRepository portalMemberships,br.com.cliniccare.repository.PatientPortalLinkCodeRepository portalLinkCodes,AppointmentRepository appointments,ClinicalRecordRepository clinicalRecords,FinancialEntryRepository financialEntries,ClinicalAttachmentRepository clinicalAttachments,org.springframework.jdbc.core.JdbcTemplate jdbc){this.appointments=appointments;this.clinicalRecords=clinicalRecords;this.financialEntries=financialEntries;this.clinicalAttachments=clinicalAttachments;this.jdbc=jdbc;patients=p;subs=s;plans=pl;scope=sc;users=u;encoder=e;audit=au;consentService=cs;planService=ps;refreshTokens=rt;therapistAccess=tas;this.portalMemberships=portalMemberships;this.portalLinkCodes=portalLinkCodes;}
 public record PatientRequest(
     @NotBlank @Size(max=180) String fullName,
     @Size(max=180) String socialName,
     @Email @Size(max=180) String email,
     @Size(max=30) String phone,
     LocalDate birthDate,
     @Size(max=20) String documentNumber,
     @Size(max=40) String gender,
     JsonNode address, JsonNode emergencyContact,
     String notes, Boolean lgpdConsent,
     @Size(max=180) String guardianName,
     @Size(max=20) String guardianDocument) {}
 @PreAuthorize("@permissionGuard.allowed(authentication, 'PATIENTS_READ')")
 @GetMapping @Transactional(readOnly=true) public List<Patient> list(@RequestParam(required=false) String q,@RequestParam(defaultValue="ACTIVE") String status){planService.requireFeature("agenda","Assinatura ativa");UUID tenant=TenantAccess.tenantId();scope.activate(tenant);Set<UUID> assigned="THERAPIST".equals(TenantAccess.principal().role())?therapistAccess.linkedPatientIds(tenant,TenantAccess.userId()):null;return patients.findAllByTenantIdOrderByFullNameAsc(tenant).stream().filter(p->assigned==null||assigned.contains(p.getId())).filter(p->status.equalsIgnoreCase("ALL")||p.getStatus().equalsIgnoreCase(status)).filter(p->q==null||p.getFullName().toLowerCase().contains(q.toLowerCase())||(p.getEmail()!=null&&p.getEmail().toLowerCase().contains(q.toLowerCase()))).toList();}
 @PreAuthorize("@permissionGuard.allowed(authentication, 'PATIENTS_WRITE')")
 @PostMapping @Transactional public Patient create(@RequestBody @jakarta.validation.Valid PatientRequest r){planService.requireFeature("agenda","Assinatura ativa");UUID tenant=TenantAccess.tenantId();scope.activate(tenant);checkPatientLimit(tenant);
  Patient p=new Patient();p.setTenantId(tenant);apply(p,r);boolean consentApplied=r.lgpdConsent()!=null&&"CLINIC_OWNER".equals(TenantAccess.principal().role());
  if(consentApplied&&Boolean.TRUE.equals(r.lgpdConsent()))p.setConsentAt(Instant.now());Patient saved=patients.saveAndFlush(p); // Garante a linha pai antes do INSERT JDBC em consents (FK patient_id).
  if(consentApplied)consentService.record(tenant,saved.getId(),"PRIVACY_AND_DATA_PROCESSING","1.0",r.lgpdConsent(),"PATIENT_CREATE",TenantAccess.userId(),null);audit.log(tenant,TenantAccess.userId(),"PATIENT_CREATED","PATIENT",saved.getId(),Map.of());return saved;}
 @PreAuthorize("@permissionGuard.allowed(authentication, 'PATIENTS_READ')")
 @GetMapping("/{id}") @Transactional(readOnly=true) public Patient get(@PathVariable UUID id){UUID tenant=TenantAccess.tenantId();scope.activate(tenant);Patient patient=patients.findByIdAndTenantId(id,tenant).orElseThrow(()->new NoSuchElementException("Paciente não encontrado."));therapistAccess.requirePatient(tenant,id);return patient;}
 @PreAuthorize("@permissionGuard.allowed(authentication, 'PATIENTS_WRITE')")
 @PutMapping("/{id}") @Transactional public Patient update(@PathVariable UUID id,@RequestBody @jakarta.validation.Valid PatientRequest r){planService.requireFeature("agenda","Assinatura ativa");Patient p=get(id);if("ANONYMIZED".equals(p.getStatus()))throw new IllegalArgumentException("Paciente anonimizado não pode ser editado nem ter dados pessoais reinseridos.");boolean previousConsent=p.isLgpdConsent();apply(p,r);boolean consentApplied=r.lgpdConsent()!=null&&"CLINIC_OWNER".equals(TenantAccess.principal().role());if(consentApplied&&previousConsent!=r.lgpdConsent()){p.setConsentAt(r.lgpdConsent()?Instant.now():null);consentService.record(TenantAccess.tenantId(),id,"PRIVACY_AND_DATA_PROCESSING","1.0",r.lgpdConsent(),"PATIENT_UPDATE",TenantAccess.userId(),null);audit.log(TenantAccess.tenantId(),TenantAccess.userId(),r.lgpdConsent()?"CONSENT_ACCEPTED":"CONSENT_REVOKED","PATIENT",id,Map.of("source","PATIENT_UPDATE"));}return patients.save(p);}
 @PreAuthorize("@permissionGuard.allowed(authentication, 'LGPD_MANAGE')")
 @DeleteMapping("/{id}") @Transactional public Map<String,String> anonymize(@PathVariable UUID id){Patient p=get(id);UUID tenant=TenantAccess.tenantId();UUID linkedUserId=portalMemberships.findByTenantIdAndPatientId(tenant,id).map(PatientPortalMembership::getUserId).orElse(null);p.setFullName("Paciente anonimizado");p.setSocialName(null);p.setEmail(null);p.setPhone(null);p.setBirthDate(null);p.setDocumentNumber(null);p.setGender(null);p.setAddress(JsonNodeFactory.instance.objectNode());p.setEmergencyContact(JsonNodeFactory.instance.objectNode());p.setNotes(null);p.setGuardianName(null);p.setGuardianDocument(null);p.setLgpdConsent(false);p.setConsentAt(null);p.setStatus("ANONYMIZED");patients.save(p);
  appointments.findAllByTenantIdAndPatientIdOrderByStartsAtAsc(tenant,id).forEach(a->{a.setTitle("Atendimento");a.setDescription(null);appointments.save(a);});
  financialEntries.findAllByTenantIdOrderByDueDateDesc(tenant).stream().filter(e->id.equals(e.getPatientId())).forEach(e->{e.setDescription("Lançamento financeiro");e.setNotes(null);financialEntries.save(e);});
  clinicalRecords.findAllByTenantIdAndPatientIdOrderByCreatedAtDesc(tenant,id).forEach(r->{if(!"SIGNED".equals(r.getStatus())){r.setTitle("Registro clínico");r.setContent(JsonNodeFactory.instance.objectNode().put("redacted",true));clinicalRecords.save(r);}clinicalAttachments.findAllByTenantIdAndClinicalRecordIdOrderByCreatedAtDesc(tenant,r.getId()).forEach(att->{try{java.nio.file.Files.deleteIfExists(java.nio.file.Path.of(att.getStoragePath()));}catch(Exception ignored){}clinicalAttachments.delete(att);});});
  portalLinkCodes.findAllByTenantIdAndPatientIdAndUsedAtIsNullAndRevokedAtIsNull(tenant,id).forEach(code->{code.setRevokedAt(Instant.now());portalLinkCodes.save(code);});
  jdbc.update("DELETE FROM patient_provider_links WHERE tenant_id=? AND patient_id=?",tenant,id);jdbc.update("DELETE FROM notifications WHERE tenant_id=? AND (title ILIKE ? OR message ILIKE ?)",tenant,"%"+id+"%","%"+id+"%");consentService.record(tenant,id,"PRIVACY_AND_DATA_PROCESSING","1.0",false,"ANONYMIZATION",TenantAccess.userId(),null);portalMemberships.deleteByTenantIdAndPatientId(tenant,id);if(linkedUserId!=null){scope.activateForUser(tenant,linkedUserId);if(!portalMemberships.existsByUserId(linkedUserId)){users.findById(linkedUserId).ifPresent(u->{u.setActive(false);u.setFullName("Paciente anonimizado");u.setEmail("anonimizado+"+u.getId()+"@anonimizado.local");u.setPatientId(null);u.setPasswordHash(encoder.encode(UUID.randomUUID().toString()));u.bumpAuthVersion();users.save(u);refreshTokens.findAllByUserIdAndRevokedAtIsNull(u.getId()).forEach(token->token.setRevokedAt(Instant.now()));});}}audit.log(tenant,TenantAccess.userId(),"PATIENT_ANONYMIZED","PATIENT",p.getId(),Map.of("policy","LGPD"));return Map.of("mensagem","Dados pessoais anonimizados nesta clínica. O acesso a outros vínculos do mesmo paciente permanece independente.");}

 @PreAuthorize("@permissionGuard.allowed(authentication, 'TEAM_WRITE') and @permissionGuard.allowed(authentication, 'LGPD_MANAGE')")
 @PostMapping("/{id}/portal-access") @Transactional
 public Map<String,Object> createPortalAccess(@PathVariable UUID id){
  planService.requireFeature("portal","Portal do paciente");
  UUID tenant=TenantAccess.tenantId();scope.activate(tenant);
  Patient patient=patients.findByIdAndTenantId(id,tenant).orElseThrow(()->new NoSuchElementException("Paciente não encontrado."));
  if(!"ACTIVE".equals(patient.getStatus()))throw new IllegalArgumentException("Somente pacientes ativos podem receber convite do portal.");
  if(portalMemberships.findByTenantIdAndPatientId(tenant,id).isPresent())throw new IllegalArgumentException("Este paciente já possui uma conta vinculada ao portal.");
  jdbc.queryForObject("select pg_advisory_xact_lock(hashtext(?))",Object.class,tenant+":portal-code:"+id);
  portalLinkCodes.findAllByTenantIdAndPatientIdAndUsedAtIsNullAndRevokedAtIsNull(tenant,id).forEach(code->{code.setRevokedAt(Instant.now());portalLinkCodes.save(code);});
  byte[] random=new byte[32];new java.security.SecureRandom().nextBytes(random);
  String rawCode=Base64.getUrlEncoder().withoutPadding().encodeToString(random);
  PatientPortalLinkCode code=new PatientPortalLinkCode();code.setTenantId(tenant);code.setPatientId(id);
  code.setTokenHash(hashPortalCode(rawCode));code.setCreatedBy(TenantAccess.userId());code.setExpiresAt(Instant.now().plus(java.time.Duration.ofHours(1)));
  portalLinkCodes.saveAndFlush(code);
  audit.log(tenant,TenantAccess.userId(),"PATIENT_PORTAL_INVITE_CREATED","PATIENT",id,Map.of("expiresAt",code.getExpiresAt().toString()));
  return Map.of("code",rawCode,"expiresAt",code.getExpiresAt(),"message","Entregue este código diretamente ao paciente. Ele é de uso único, expira em 1 hora e não utiliza correspondência de e-mail para conceder acesso.");
 }
 private String hashPortalCode(String value){try{return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));}catch(java.security.NoSuchAlgorithmException ex){throw new IllegalStateException(ex);}}

 @PreAuthorize("@permissionGuard.allowed(authentication, 'LGPD_MANAGE')")
 @PatchMapping("/{id}/consent") @Transactional public Map<String,Object> consent(@PathVariable UUID id,@RequestBody Map<String,Boolean> body){Patient p=get(id);if("ANONYMIZED".equals(p.getStatus()))throw new IllegalArgumentException("Paciente anonimizado não pode ter consentimento alterado.");boolean value=Boolean.TRUE.equals(body.get("accepted"));p.setLgpdConsent(value);p.setConsentAt(value?Instant.now():null);patients.save(p);consentService.record(TenantAccess.tenantId(),id,"PRIVACY_AND_DATA_PROCESSING","1.0",value,"CONSENT_ENDPOINT",TenantAccess.userId(),null);audit.log(TenantAccess.tenantId(),TenantAccess.userId(),value?"CONSENT_ACCEPTED":"CONSENT_REVOKED","PATIENT",id,Map.of());return Map.of("accepted",value,"updatedAt",Instant.now());}

 @GetMapping("/{id}/data-export") @Transactional @PreAuthorize("@permissionGuard.allowed(authentication, 'LGPD_MANAGE')") public Map<String,Object> dataExport(@PathVariable UUID id){UUID t=TenantAccess.tenantId();scope.activate(t);Patient p=patients.findByIdAndTenantId(id,t).orElseThrow(()->new NoSuchElementException("Paciente não encontrado."));
  Map<String,Object> result=new LinkedHashMap<>();result.put("patient",p);
  result.put("appointments",appointments.findAllByTenantIdAndPatientIdOrderByStartsAtAsc(t,id));
  result.put("signedClinicalRecords",clinicalRecords.findAllByTenantIdAndPatientIdOrderByCreatedAtDesc(t,id).stream().filter(r->"SIGNED".equals(r.getStatus())).toList());
  result.put("financialEntries",financialEntries.findAllByTenantIdOrderByDueDateDesc(t).stream().filter(e->id.equals(e.getPatientId())).toList());
  result.put("consents",jdbc.queryForList("SELECT consent_type,version,accepted,accepted_at,revoked_at,created_at FROM consents WHERE tenant_id=? AND patient_id=? ORDER BY created_at",t,id));
  result.put("generatedAt",Instant.now());result.put("notice","Exportação de dados pessoais para atendimento de solicitação LGPD.");
  audit.log(t,TenantAccess.userId(),"PATIENT_DATA_EXPORT","PATIENT",id,Map.of());return result;}
 private void apply(Patient p,PatientRequest r){
  if(r.birthDate()!=null){LocalDate today=LocalDate.now(ZoneId.of("America/Sao_Paulo"));
   if(r.birthDate().isAfter(today))throw new IllegalArgumentException("A data de nascimento não pode estar no futuro.");
   if(r.birthDate().isBefore(today.minusYears(130)))throw new IllegalArgumentException("Informe uma data de nascimento válida.");
   if(r.birthDate().isAfter(today.minusYears(18))&&(r.guardianName()==null||r.guardianName().isBlank()))throw new IllegalArgumentException("Paciente menor de idade exige o nome do responsável.");}
  if(r.notes()!=null&&r.notes().length()>5000)throw new IllegalArgumentException("As observações devem ter até 5.000 caracteres.");
  p.setFullName(r.fullName().trim());
  p.setSocialName(blankToNull(r.socialName()));
  p.setEmail(normalizeEmail(r.email()));
  p.setPhone(blankToNull(r.phone()));
  p.setBirthDate(r.birthDate());
  p.setDocumentNumber(blankToNull(r.documentNumber()));
  p.setGender(blankToNull(r.gender()));
  p.setAddress(r.address()==null?JsonNodeFactory.instance.objectNode():r.address());
  p.setEmergencyContact(r.emergencyContact()==null?JsonNodeFactory.instance.objectNode():r.emergencyContact());
  p.setNotes(blankToNull(r.notes()));
  p.setGuardianName(blankToNull(r.guardianName()));
  p.setGuardianDocument(blankToNull(r.guardianDocument()));
  // Consentimento LGPD só é alterado pelo proprietário (LGPD_MANAGE) ou pelo portal.
   if(r.lgpdConsent()!=null&&"CLINIC_OWNER".equals(TenantAccess.principal().role()))p.setLgpdConsent(r.lgpdConsent());
 }
 private String normalizeEmail(String value){String normalized=blankToNull(value);return normalized==null?null:normalized.toLowerCase(Locale.ROOT);}
 private String blankToNull(String value){return value==null||value.isBlank()?null:value.trim();}
 private void checkPatientLimit(UUID tenant){Subscription s=subs.findFirstByTenantIdOrderByCreatedAtDesc(tenant).orElseThrow();Plan p=plans.findById(s.getPlanId()).orElseThrow();if(patients.countByTenantIdAndStatus(tenant,"ACTIVE")>=p.getMaxPatients())throw new IllegalArgumentException("Limite de pacientes do plano atingido. Faça upgrade para continuar.");}
}
