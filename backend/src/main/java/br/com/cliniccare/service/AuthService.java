package br.com.cliniccare.service;

import br.com.cliniccare.domain.*;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import br.com.cliniccare.dto.AuthDtos.*;
import br.com.cliniccare.repository.*;
import br.com.cliniccare.security.*;
import br.com.cliniccare.tenant.TenantScope;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.text.Normalizer;
import java.util.*;

@Service
public class AuthService {
 private static final org.slf4j.Logger log=org.slf4j.LoggerFactory.getLogger(AuthService.class);
 private static final long LOGIN_WINDOW_MILLIS = 15 * 60 * 1000L;
 private static final int LOGIN_MAX_FAILURES = 5;
 private static final class AttemptWindow { int failures; long startedAt; long blockedUntil; AttemptWindow(long now){startedAt=now;} }
 private final java.util.concurrent.ConcurrentHashMap<String,AttemptWindow> attemptWindows = new java.util.concurrent.ConcurrentHashMap<>();
 private final java.util.concurrent.atomic.AtomicInteger attemptsSinceCleanup = new java.util.concurrent.atomic.AtomicInteger();
 private volatile String dummyPasswordHash;

 /** Limpeza periódica: janelas expiradas não acumulam em memória (anti-DoS). */
 private static final int MAX_ATTEMPT_WINDOWS = 10_000;
 private void cleanupExpiredWindows(long now){
  if(attemptsSinceCleanup.incrementAndGet() < 100 && attemptWindows.size() < 1000) return;
  attemptsSinceCleanup.set(0);
  attemptWindows.entrySet().removeIf(e -> e.getValue().blockedUntil <= now && now - e.getValue().startedAt > LOGIN_WINDOW_MILLIS);
  // Teto rígido: as chaves são controladas por quem ataca (e-mail/IP forjado).
  if (attemptWindows.size() >= MAX_ATTEMPT_WINDOWS) {
   attemptWindows.entrySet().stream()
    .sorted(java.util.Comparator.comparingLong(e -> e.getValue().startedAt))
    .limit(attemptWindows.size() - MAX_ATTEMPT_WINDOWS + 1000)
    .forEach(e -> attemptWindows.remove(e.getKey(), e.getValue()));
  }
 }
 /** Bloqueia se a chave já estourou o limite na janela. Chave deve vir hasheada/sem PII. */
 public void assertNotRateLimited(String scope,String key,int maxAttempts,long windowMillis){
  long now=System.currentTimeMillis(); cleanupExpiredWindows(now);
  AttemptWindow w=attemptWindows.get(scope+"|"+key);
  if(w!=null) synchronized(w){ if(w.blockedUntil>now) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Muitas tentativas. Aguarde alguns minutos antes de tentar novamente."); }
 }
 /** Registra uma tentativa/falha e bloqueia ao atingir o limite. */
 public void recordAttempt(String scope,String key,int maxAttempts,long windowMillis){
  long now=System.currentTimeMillis(); cleanupExpiredWindows(now);
  AttemptWindow w=attemptWindows.computeIfAbsent(scope+"|"+key,k->new AttemptWindow(now));
  synchronized(w){
   if(w.blockedUntil>now) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Muitas tentativas. Aguarde alguns minutos antes de tentar novamente.");
   if(now-w.startedAt>windowMillis){w.failures=0;w.startedAt=now;w.blockedUntil=0;}
   w.failures++;
   if(w.failures>=maxAttempts) w.blockedUntil=now+windowMillis;
  }
 }
 public void clearAttempts(String scope,String key){attemptWindows.remove(scope+"|"+key);}
 /** Devolve uma reserva da janela (ex.: login com senha certa na janela do IP). */
 public void releaseAttempt(String scope,String key){
  AttemptWindow w=attemptWindows.get(scope+"|"+key);
  if(w!=null) synchronized(w){ if(w.failures>0) w.failures--; }
 }
 private static final java.util.Set<String> COMMON_PASSWORDS = java.util.Set.of(
  "123456789012","123456789123","1234567890ab","password1234","senha1234567","qwerty123456",
  "111111111111","000000000000","abc123456789","cliniccare123","admin1234567","letmein12345");
 static void validatePasswordPolicy(String password){
  if(password==null||password.length()<12) throw new IllegalArgumentException("A senha deve possuir ao menos 12 caracteres.");
  if(password.getBytes(StandardCharsets.UTF_8).length>72) throw new IllegalArgumentException("A senha deve possuir no máximo 72 bytes.");
  String lower=password.toLowerCase(Locale.ROOT);
  if(COMMON_PASSWORDS.contains(lower)||lower.chars().distinct().count()<=3)
   throw new IllegalArgumentException("Escolha uma senha menos previsível (evite sequências e repetições).");
 }
 private final AuthEmailTokenRepository emailTokens; private final TenantRepository tenants; private final AppUserRepository users; private final PlanRepository plans; private final SubscriptionRepository subscriptions;
 private final RefreshTokenRepository refreshTokens; private final PatientRepository patients; private final PatientPortalMembershipRepository memberships; private final TeamInvitationRepository invitations; private final TenantPlanService tenantPlanService; private final PatientPortalLinkCodeRepository portalLinkCodes; private final String frontendUrl; private final br.com.cliniccare.service.ConsentService consentService; private final PasswordEncoder encoder; private final JwtService jwt; private final TenantScope scope; private final long refreshDays;
 public AuthService(TenantRepository tenants,AppUserRepository users,PlanRepository plans,SubscriptionRepository subscriptions,RefreshTokenRepository refreshTokens,PatientRepository patients,br.com.cliniccare.service.ConsentService consentService,PatientPortalMembershipRepository memberships,TeamInvitationRepository invitations,TenantPlanService tenantPlanService,PatientPortalLinkCodeRepository portalLinkCodes,AuthEmailTokenRepository emailTokens,PasswordEncoder encoder,JwtService jwt,TenantScope scope,@Value("${app.jwt.refresh-token-days}") long refreshDays,@Value("${app.frontend-url}") String frontendUrl){
  this.tenants=tenants;this.users=users;this.plans=plans;this.subscriptions=subscriptions;this.refreshTokens=refreshTokens;this.patients=patients;this.consentService=consentService;this.memberships=memberships;this.invitations=invitations;this.tenantPlanService=tenantPlanService;this.portalLinkCodes=portalLinkCodes;this.emailTokens=emailTokens;this.encoder=encoder;this.jwt=jwt;this.scope=scope;this.refreshDays=refreshDays;this.frontendUrl=frontendUrl;
 }
 @Transactional public RegisterResponse register(RegisterRequest req){ return register(req,"unknown"); }
 @Transactional public RegisterResponse register(RegisterRequest req,String remoteAddress){
  String email=req.email().trim().toLowerCase(Locale.ROOT);
  validatePasswordPolicy(req.password());
  recordAttempt("register",hash(email),10,60*60*1000L);
  recordAttempt("register-ip",hash(Objects.toString(remoteAddress,"unknown")),10,60*60*1000L);
  if(users.findByEmailIgnoreCase(email).isPresent()) throw new IllegalArgumentException("Não foi possível concluir o cadastro com os dados informados. Verifique os dados, tente outro e-mail ou entre com sua conta.");
  String accountType=req.accountType()==null||req.accountType().isBlank()?"OWNER":req.accountType().trim().toUpperCase(Locale.ROOT);
  if("OWNER".equals(accountType)||"SOLO".equals(accountType)){
   boolean solo="SOLO".equals(accountType)||"SOLO".equalsIgnoreCase(Objects.toString(req.operatingMode(),"TEAM"));
   if(req.clinicName()==null||req.clinicName().isBlank())throw new IllegalArgumentException("Informe o nome da clínica.");
   Plan plan=plans.findByCodeAndActiveTrue("CLINICA").orElseThrow(()->new IllegalStateException("Plano Clínica não cadastrado."));
   Tenant tenant=new Tenant();tenant.setName(req.clinicName().trim());tenant.setSlug(slug(req.clinicName())+"-"+UUID.randomUUID().toString().substring(0,6));tenant.setEmail(email);tenant.setPhone(req.phone());tenant.setOperatingMode(solo?"SOLO":"TEAM");tenants.saveAndFlush(tenant);
   scope.activate(tenant.getId());
   AppUser user=new AppUser();user.setTenantId(tenant.getId());user.setFullName(req.fullName().trim());user.setEmail(email);user.setPasswordHash(encoder.encode(req.password()));user.setRole("CLINIC_OWNER");
   if(solo){
    if(req.specialtyCode()==null||req.specialtyCode().isBlank())throw new IllegalArgumentException("Informe sua especialidade ou área de atuação para configurar a agenda.");
    if(req.workDays()==null||req.workDays().isBlank())throw new IllegalArgumentException("Selecione ao menos um dia de atendimento.");
    if(req.workStartTime()==null||req.workEndTime()==null||!req.workEndTime().isAfter(req.workStartTime()))throw new IllegalArgumentException("Informe um horário de início e fim válido para sua agenda.");
    Set<String> validDays=Set.of("MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY");
    List<String> selectedDays=Arrays.stream(req.workDays().split(",")).map(String::trim).filter(v->!v.isBlank()).distinct().toList();
    if(selectedDays.isEmpty()||!validDays.containsAll(selectedDays))throw new IllegalArgumentException("Há um dia da semana inválido na disponibilidade.");
    user.setSpecialtyCode(req.specialtyCode().trim().toUpperCase(Locale.ROOT));
    user.setWorkDays(String.join(",",selectedDays));user.setWorkStartTime(req.workStartTime());user.setWorkEndTime(req.workEndTime());
   }
   users.saveAndFlush(user);
   Subscription sub=new Subscription();sub.setTenantId(tenant.getId());sub.setPlanId(plan.getId());sub.setStatus("TRIAL");sub.setTrialEndsAt(LocalDate.now().plusDays(14));sub.setDueDate(LocalDate.now().plusDays(14));subscriptions.save(sub);
   sendConfirmationEmail(user);
   return new RegisterResponse("PENDING_EMAIL_CONFIRMATION",(solo?"Espaço autônomo criado. ":"Clínica criada. ")+"Enviamos um link de confirmação para "+email+". Confirme seu e-mail para entrar — o link vale por 24 horas.",null);
  }
  if("EMPLOYEE".equals(accountType)){
   if(req.invitationToken()==null||req.invitationToken().isBlank())throw new IllegalArgumentException("Funcionários só podem criar conta por um convite enviado pela clínica.");
   String invitationHash=hash(req.invitationToken().trim());
   recordAttempt("invitation-register",invitationHash,10,60*60*1000L);
   scope.activateInvitationLookup(invitationHash);
   TeamInvitation invitation=invitations.lockActiveByTokenHash(invitationHash)
    .orElseThrow(()->new IllegalArgumentException("Convite inválido, já utilizado ou revogado. Solicite um novo link à clínica."));
   if(invitation.getExpiresAt().isBefore(Instant.now()))throw new IllegalArgumentException("Este convite expirou. Solicite um novo link à clínica.");
   scope.activate(invitation.getTenantId());
   Tenant invitedTenant=activeTenant(invitation.getTenantId());
   if(!Set.of("CLINIC_ADMIN","COORDINATOR","THERAPIST","RECEPTIONIST","STAFF").contains(invitation.getRole()))throw new IllegalArgumentException("O convite possui uma função inválida.");
   scope.activate(invitedTenant.getId());
   AppUser employee=new AppUser();employee.setTenantId(invitedTenant.getId());employee.setFullName(req.fullName().trim());employee.setEmail(email);employee.setPasswordHash(encoder.encode(req.password()));employee.setRole(invitation.getRole());employee.setActive(false);employee.setEmploymentType("SERVICE_PROVIDER");
   users.saveAndFlush(employee);
   invitation.setUsedAt(Instant.now());invitations.save(invitation);
   sendConfirmationEmail(employee);
   return new RegisterResponse("PENDING_APPROVAL","Cadastro enviado para "+invitedTenant.getName()+". Confirme seu e-mail pelo link que enviamos para "+email+" e aguarde a clínica revisar seu perfil, configurar remuneração e ativar o acesso.",null);
  }
  if("PATIENT".equals(accountType)){
   if(!Boolean.TRUE.equals(req.termsAccepted()))throw new IllegalArgumentException("Para criar o acesso, confirme que leu e aceita a Política de Privacidade e o tratamento dos dados necessários ao atendimento.");
   if(req.portalLinkCode()==null||req.portalLinkCode().isBlank())throw new IllegalArgumentException("O cadastro de paciente exige um código individual de uso único emitido pela clínica.");
   return registerPatientUsingPortalCode(req,email);
   /* O cadastro direto por lista pública de clínicas foi desativado para impedir enumeração e associação por e-mail. */

  }
  throw new IllegalArgumentException("Selecione se o cadastro é de paciente, funcionário ou dono da clínica.");
 }
 private RegisterResponse registerPatientUsingPortalCode(RegisterRequest req,String email){
  String hash=hash(req.portalLinkCode().trim());
  recordAttempt("portal-code",hash,10,60*60*1000L);
  scope.activatePortalCodeLookup(hash);
  PatientPortalLinkCode link=portalLinkCodes.findByTokenHashAndUsedAtIsNullAndRevokedAtIsNull(hash)
   .orElseThrow(()->new IllegalArgumentException("Código de acesso inválido, expirado ou já utilizado. Solicite um novo código à clínica."));
  if(link.getExpiresAt().isBefore(Instant.now()))throw new IllegalArgumentException("Este código expirou. Solicite um novo código à clínica.");
  UUID tenantId=link.getTenantId();scope.activate(tenantId);
  Tenant tenant=activeTenant(tenantId);ensureTenantSubscription(tenantId);
  if(!tenantPlanService.hasFeatureForTenant(tenantId,"portal"))throw new IllegalArgumentException("O portal não está habilitado no plano desta clínica.");
  Patient patient=patients.findByIdAndTenantId(link.getPatientId(),tenantId).orElseThrow(()->new IllegalArgumentException("O cadastro de paciente associado ao código não está mais disponível."));
  if(!"ACTIVE".equals(patient.getStatus()))throw new IllegalArgumentException("O cadastro de paciente não está ativo.");
  if(memberships.findByTenantIdAndPatientId(tenantId,patient.getId()).isPresent())throw new IllegalArgumentException("Este paciente já possui uma conta de portal vinculada.");
  AppUser user=new AppUser();user.setTenantId(tenantId);user.setPatientId(patient.getId());user.setFullName(req.fullName().trim());user.setEmail(email);user.setPasswordHash(encoder.encode(req.password()));user.setRole("PATIENT");user.setActive(true);users.saveAndFlush(user);
  patient.setLgpdConsent(true);patient.setConsentAt(Instant.now());patients.save(patient);
  scope.activateForUser(tenantId,user.getId());
  PatientPortalMembership membership=new PatientPortalMembership();membership.setTenantId(tenantId);membership.setPatientId(patient.getId());membership.setUserId(user.getId());memberships.save(membership);
  link.setUsedAt(Instant.now());portalLinkCodes.save(link);
  consentService.record(tenantId,patient.getId(),"PRIVACY_AND_DATA_PROCESSING","1.0",true,"PATIENT_PORTAL_REGISTRATION",user.getId(),null);
  sendConfirmationEmail(user);
  return new RegisterResponse("PENDING_EMAIL_CONFIRMATION","Acesso ao portal vinculado ao cadastro indicado pela clínica. Enviamos um link de confirmação para "+email+". Confirme seu e-mail para entrar — o link vale por 24 horas.",null);
 }
 @Transactional(readOnly=true) public InvitationPreview previewInvitation(String rawToken){
  if(rawToken==null||rawToken.isBlank())throw new IllegalArgumentException("Link de convite inválido.");
  String tokenHash=hash(rawToken.trim());
  recordAttempt("invitation-preview",tokenHash,20,LOGIN_WINDOW_MILLIS);
  scope.activateInvitationLookup(tokenHash);
  TeamInvitation invitation=invitations.findByTokenHashAndUsedAtIsNullAndRevokedAtIsNull(tokenHash)
   .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Convite inválido, utilizado ou revogado."));
  if(invitation.getExpiresAt().isBefore(Instant.now()))throw new ResponseStatusException(HttpStatus.GONE,"Este convite expirou. Solicite outro link à clínica.");
  scope.activate(invitation.getTenantId());
  Tenant tenant=tenants.findById(invitation.getTenantId()).filter(t->"ACTIVE".equals(t.getStatus()))
   .orElseThrow(()->new ResponseStatusException(HttpStatus.GONE,"A clínica deste convite não está disponível."));
  return new InvitationPreview(tenant.getName(),invitation.getRole(),invitation.getExpiresAt());
 }
 @Transactional(readOnly=true) public List<PublicClinic> publicClinics(){
  // O diretório público foi removido. A clínica entrega um código individual de uso único ao paciente.
  return List.of();
 }
 private Tenant resolveClinic(String clinicSlug){
  if(clinicSlug==null||clinicSlug.isBlank())throw new IllegalArgumentException("Selecione a clínica à qual deseja se vincular.");
  Tenant tenant=tenants.findBySlug(clinicSlug.trim()).orElseThrow(()->new IllegalArgumentException("Clínica não encontrada. Selecione uma clínica disponível."));
  if(!"ACTIVE".equals(tenant.getStatus()))throw new IllegalArgumentException("Esta clínica não está aceitando novos cadastros.");
  if(!tenantPlanService.hasFeatureForTenant(tenant.getId(),"portal"))throw new IllegalArgumentException("O portal do paciente não está habilitado nesta clínica.");
  return tenant;
 }
 @Transactional public AuthResponse login(LoginRequest req){ return login(req, "unknown"); }
 @Transactional public AuthResponse login(LoginRequest req, String remoteAddress){
  String normalizedEmail=req.email().trim().toLowerCase(Locale.ROOT);
  String rateKey=hash(Objects.toString(remoteAddress,"unknown")+"|"+normalizedEmail);
  // Reserva antes do BCrypt, sem corrida: limites por IP+e-mail, conta e IP.
  recordAttempt("login",rateKey,LOGIN_MAX_FAILURES,LOGIN_WINDOW_MILLIS);
  recordAttempt("login-acct",hash(normalizedEmail),20,LOGIN_WINDOW_MILLIS);
  recordAttempt("login-ip",hash(Objects.toString(remoteAddress,"unknown")),50,LOGIN_WINDOW_MILLIS);
  AppUser user=users.findByEmailIgnoreCase(normalizedEmail).orElse(null);
  // BCrypt dummy para usuário inexistente: reduz enumeração por timing.
  String hashToCheck=user!=null?user.getPasswordHash():dummyHash();
  boolean passwordOk=req.password()!=null && encoder.matches(req.password(),hashToCheck);
  if(user==null || !user.isActive() || !passwordOk){
   throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"E-mail ou senha inválidos.");
  }
  clearAttempts("login",rateKey); clearAttempts("login-acct",hash(normalizedEmail));
  // Senha certa devolve a reserva do IP: login legítimo não acumula igual a
  // falha, senão clínica atrás de NAT bate no teto sem errar senha nenhuma.
  releaseAttempt("login-ip",hash(Objects.toString(remoteAddress,"unknown")));
  // Só revela a pendência depois da senha certa (sem oráculo de enumeração).
  if(!user.isEmailVerified())
   throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Confirme seu e-mail para entrar. Enviamos um link de confirmação no cadastro — se não encontrar, peça um novo abaixo.");
  user.setLastLoginAt(Instant.now());
  if("PATIENT".equals(user.getRole())){
   PatientPortalMembership membership=defaultMembership(user);
   Tenant tenant=activeTenant(membership.getTenantId());
   ensureTenantSubscription(tenant.getId());
   return issue(user,tenant.getName(),membership.getTenantId(),membership.getPatientId());
  }
  String clinic="ClinicCare";
  if(user.getTenantId()!=null){Tenant tenant=activeTenant(user.getTenantId());ensureTenantSubscription(user.getTenantId());scope.activate(user.getTenantId());clinic=tenant.getName();}
  return issue(user,clinic);
 }
 @Transactional(noRollbackFor = ResponseStatusException.class) public AuthResponse refresh(RefreshRequest req){
  String hash=hash(req.refreshToken());
  recordAttempt("refresh",hash,30,LOGIN_WINDOW_MILLIS);
  RefreshToken token=refreshTokens.findByTokenHash(hash).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Refresh token inválido."));
  if(token.getRevokedAt()!=null){
   // Reuso de refresh já rotacionado/revogado: possível roubo -> revoga a família inteira.
   refreshTokens.revokeAllActiveByUserId(token.getUserId(),Instant.now());
   throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Sessão inválida. Entre novamente.");
  }
  Instant familyStart=token.getFamilyStartedAt()!=null?token.getFamilyStartedAt():token.getCreatedAt();
  if(familyStart!=null&&familyStart.plus(Duration.ofDays(30)).isBefore(Instant.now())){refreshTokens.revokeAllActiveByUserId(token.getUserId(),Instant.now());throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Sessão expirada. Entre novamente.");}
  if(token.getExpiresAt().isBefore(Instant.now())){refreshTokens.revokeIfActive(token.getId(),Instant.now());throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Sessão expirada. Entre novamente.");}
  AppUser user=users.findById(token.getUserId()).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Usuário não encontrado."));
  if (!user.isActive()) { refreshTokens.revokeIfActive(token.getId(),Instant.now()); throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Esta conta está desativada. Entre em contato com a clínica."); }
  if (!user.isEmailVerified()) { refreshTokens.revokeIfActive(token.getId(),Instant.now()); throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Confirme seu e-mail para entrar."); }
  if(refreshTokens.revokeIfActive(token.getId(),Instant.now())==0){
   refreshTokens.revokeAllActiveByUserId(token.getUserId(),Instant.now());
   throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Sessão inválida. Entre novamente.");
  }
  if("PATIENT".equals(user.getRole())){
   UUID tenantId=token.getTenantId()!=null?token.getTenantId():user.getTenantId();
   UUID patientId=token.getPatientId()!=null?token.getPatientId():user.getPatientId();
   if(tenantId==null||patientId==null)throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Vínculo de clínica do paciente não encontrado. Entre novamente.");
   scope.activateForUser(tenantId,user.getId());
   if(!memberships.existsByTenantIdAndUserIdAndPatientId(tenantId,user.getId(),patientId))throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"O vínculo com esta clínica não está mais ativo.");
   Tenant tenant=activeTenant(tenantId);ensureTenantSubscription(tenantId);
   return issue(user,tenant.getName(),tenantId,patientId,familyStart);
  }
  String clinic="ClinicCare";
  if(user.getTenantId()!=null){Tenant tenant=activeTenant(user.getTenantId());ensureTenantSubscription(user.getTenantId());scope.activate(user.getTenantId());clinic=tenant.getName();}
  return issue(user,clinic,user.getTenantId(),user.getPatientId(),familyStart);
 }
 @Transactional public AuthResponse switchPortalClinic(UUID userId, UUID tenantId){
  AppUser user=users.findById(userId).filter(u->u.isActive()&&"PATIENT".equals(u.getRole())).orElseThrow(()->new ResponseStatusException(HttpStatus.FORBIDDEN,"Somente pacientes podem alternar a clínica do portal."));
  scope.activateForUser(user.getTenantId(),user.getId());
  PatientPortalMembership membership=memberships.findByTenantIdAndUserId(tenantId,userId).orElseThrow(()->new ResponseStatusException(HttpStatus.FORBIDDEN,"Sua conta não está vinculada a esta clínica."));
  Tenant tenant=activeTenant(tenantId);
  ensureTenantSubscription(tenantId);
  if(!tenantPlanService.hasFeatureForTenant(tenantId,"portal"))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"O portal do paciente não está habilitado nesta clínica.");
  refreshTokens.revokeAllActiveByUserId(userId,Instant.now());user.bumpAuthVersion();users.save(user);
  return issue(user,tenant.getName(),tenantId,membership.getPatientId());
 }
 private PatientPortalMembership defaultMembership(AppUser user){
  UUID baseTenant=user.getTenantId();
  if(baseTenant==null)throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Conta de paciente sem clínica inicial.");
  scope.activateForUser(baseTenant,user.getId());
  List<PatientPortalMembership> links=memberships.findAllByUserIdOrderByCreatedAtAsc(user.getId());
  return links.stream().filter(m->m.getTenantId().equals(baseTenant)&&m.getPatientId().equals(user.getPatientId()))
   .filter(m->usablePortalTenant(m.getTenantId())).findFirst()
   .or(()->links.stream().filter(m->usablePortalTenant(m.getTenantId())).findFirst())
   .orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Nenhuma clínica ativa está vinculada a esta conta."));
 }
 private boolean usablePortalTenant(UUID tenantId){
  Tenant tenant=tenants.findById(tenantId).orElse(null);
  return tenant!=null&&"ACTIVE".equals(tenant.getStatus())&&tenantPlanService.hasFeatureForTenant(tenantId,"portal");
 }
 private Tenant activeTenant(UUID tenantId){
  Tenant tenant=tenants.findById(tenantId).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Clínica não encontrada."));
  if(!"ACTIVE".equals(tenant.getStatus()))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"O acesso desta clínica está suspenso.");
  return tenant;
 }
 private void ensureTenantSubscription(UUID tenantId){
  scope.activate(tenantId);
  Subscription subscription=subscriptions.findFirstByTenantIdOrderByCreatedAtDesc(tenantId).orElse(null);
  if(subscription!=null&&"CANCELED".equals(subscription.getStatus()))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"A assinatura desta clínica foi cancelada.");
 }
 @Transactional public void logout(String raw){if(raw==null||raw.isBlank())return;refreshTokens.findByTokenHashAndRevokedAtIsNull(hash(raw)).ifPresent(t->{refreshTokens.revokeIfActive(t.getId(),Instant.now());users.findById(t.getUserId()).ifPresent(u->{u.bumpAuthVersion();users.save(u);});});}


 // ---- Confirmação de e-mail ----
 // Token aleatório de uso único, guardado só como hash. Link leva o token no
 // fragmento (#), igual ao convite: não vai pra log de servidor nem Referer.
 // Sem provedor de e-mail ainda: o link sai no log do servidor (fallback
 // local). O envio de verdade entra na etapa do e-mail transacional.
 /** Troca de e-mail pela equipe: novo endereço precisa confirmar de novo. */
 @Transactional public void requestEmailConfirmation(AppUser user){sendConfirmationEmail(user);}
 private void sendConfirmationEmail(AppUser user){
  String raw=createEmailToken(user,AuthEmailToken.EMAIL_CONFIRMATION,Duration.ofHours(24));
  String link=frontendBase()+"/confirmar-email#token="+raw;
  log.info("Confirmação de e-mail para {}: {} (link válido por 24 horas)",user.getEmail(),link);
 }
 private String createEmailToken(AppUser user,String purpose,Duration ttl){
  emailTokens.revokeUnusedByUserIdAndPurpose(user.getId(),purpose,Instant.now());
  String raw=Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes(32));
  AuthEmailToken token=new AuthEmailToken();
  token.setUserId(user.getId());token.setPurpose(purpose);token.setTokenHash(hash(raw));
  token.setExpiresAt(Instant.now().plus(ttl));
  emailTokens.save(token);
  return raw;
 }
 @Transactional public void confirmEmail(String rawToken,String remoteAddress){
  recordAttempt("confirm-email-ip",hash(Objects.toString(remoteAddress,"unknown")),30,LOGIN_WINDOW_MILLIS);
  String tokenHash=emailTokenHash(rawToken);
  recordAttempt("confirm-email",tokenHash,10,LOGIN_WINDOW_MILLIS);
  AuthEmailToken token=emailTokens.findByTokenHash(tokenHash)
   .filter(t->AuthEmailToken.EMAIL_CONFIRMATION.equals(t.getPurpose()))
   .orElseThrow(()->new IllegalArgumentException("Link de confirmação inválido ou expirado. Peça um novo link e tente de novo."));
  if(emailTokens.consumeIfValid(tokenHash,AuthEmailToken.EMAIL_CONFIRMATION,Instant.now())==0)
   throw new IllegalArgumentException("Link de confirmação inválido ou expirado. Peça um novo link e tente de novo.");
  AppUser user=users.findById(token.getUserId())
   .orElseThrow(()->new IllegalArgumentException("Link de confirmação inválido ou expirado. Peça um novo link e tente de novo."));
  if(!user.isEmailVerified()){user.setEmailVerifiedAt(Instant.now());users.saveAndFlush(user);}
  emailTokens.revokeUnusedByUserIdAndPurpose(user.getId(),AuthEmailToken.EMAIL_CONFIRMATION,Instant.now());
 }
 /** Resposta genérica sempre: não revela se o e-mail existe ou já foi confirmado. */
 @Transactional public String resendConfirmation(String rawEmail,String remoteAddress){
  String email=rawEmail==null?"":rawEmail.trim().toLowerCase(Locale.ROOT);
  recordAttempt("resend-confirmation",hash(email),5,60*60*1000L);
  recordAttempt("resend-confirmation-ip",hash(Objects.toString(remoteAddress,"unknown")),20,60*60*1000L);
  users.findByEmailIgnoreCase(email).filter(u->!u.isEmailVerified()).ifPresent(this::sendConfirmationEmail);
  return "Se houver uma conta aguardando confirmação para esse e-mail, enviamos um novo link. Confira sua caixa de entrada.";
 }
 private String emailTokenHash(String rawToken){
  if(rawToken==null||rawToken.isBlank())throw new IllegalArgumentException("Link inválido ou expirado. Peça um novo link e tente de novo.");
  return hash(rawToken.trim());
 }
 private String frontendBase(){
  String base=frontendUrl==null?"":frontendUrl.trim();
  return base.endsWith("/")?base.substring(0,base.length()-1):base;
 }
 @Transactional public void changePassword(UUID userId,String currentPassword,String newPassword){recordAttempt("change-password",hash(userId.toString()),5,LOGIN_WINDOW_MILLIS);validatePasswordPolicy(newPassword);AppUser user=users.findById(userId).orElseThrow(()->new NoSuchElementException("Usuário não encontrado."));if(currentPassword==null||!encoder.matches(currentPassword,user.getPasswordHash()))throw new IllegalArgumentException("Senha atual incorreta.");user.setPasswordHash(encoder.encode(newPassword));user.setMustChangePassword(false);user.setPasswordChangedAt(Instant.now());user.bumpAuthVersion();users.saveAndFlush(user);refreshTokens.revokeAllActiveByUserId(userId,Instant.now());clearAttempts("change-password",hash(userId.toString()));}
 private AuthResponse issue(AppUser user,String clinic){return issue(user,clinic,user.getTenantId(),user.getPatientId(),Instant.now());}
 private AuthResponse issue(AppUser user,String clinic,UUID t,UUID p){return issue(user,clinic,t,p,Instant.now());}
 private AuthResponse issue(AppUser user,String clinic,UUID contextTenantId,UUID contextPatientId,Instant familyStart){
  AuthPrincipal principal=new AuthPrincipal(user.getId(),contextTenantId,user.getEmail(),user.getRole(),user.getFullName(),contextPatientId);
  String raw=Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes(48)); RefreshToken token=new RefreshToken();token.setUserId(user.getId());token.setTenantId(contextTenantId);token.setPatientId(contextPatientId);token.setTokenHash(hash(raw));Instant absoluteCap=(familyStart==null?Instant.now():familyStart).plus(Duration.ofDays(30));
  Instant sliding=Instant.now().plus(Duration.ofDays(refreshDays));
  token.setFamilyStartedAt(familyStart==null?Instant.now():familyStart);
  token.setExpiresAt(sliding.isBefore(absoluteCap)?sliding:absoluteCap);refreshTokens.save(token);
  return new AuthResponse(jwt.generateAccessToken(principal,user.getPasswordChangedAt(),user.getAuthVersion()),raw,new UserView(user.getId().toString(),user.getFullName(),user.getEmail(),user.getRole(),contextTenantId==null?null:contextTenantId.toString(),contextPatientId==null?null:contextPatientId.toString(),user.getEmploymentType()),clinic,user.isMustChangePassword());
 }
 private String dummyHash(){String h=dummyPasswordHash;if(h==null){h=encoder.encode("cliniccare-dummy-password-for-timing");dummyPasswordHash=h;}return h;}
 private byte[] randomBytes(int n){byte[] b=new byte[n];new SecureRandom().nextBytes(b);return b;}
 private String hash(String value){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
 private String slug(String value){String n=Normalizer.normalize(value,Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+","-").replaceAll("(^-|-$)","");return n.isBlank()?"clinica":n;}
}
