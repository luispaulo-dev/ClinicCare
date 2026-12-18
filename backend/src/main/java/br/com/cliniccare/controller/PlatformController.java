package br.com.cliniccare.controller;

import br.com.cliniccare.domain.*;
import br.com.cliniccare.repository.*;
import br.com.cliniccare.tenant.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.time.*;
import java.util.*;

@RestController
@RequestMapping("/api/platform")
public class PlatformController {
 private final PlanRepository plans; private final SubscriptionRepository subscriptions; private final TenantRepository tenants;
 private final TenantScope scope; private final PatientRepository patients; private final AppUserRepository users;
 private final br.com.cliniccare.service.TenantPlanService planService; private final boolean billingSimulation; private final UnitRepository units; private final br.com.cliniccare.service.AuditService audit;
 public PlatformController(PlanRepository p, SubscriptionRepository s, TenantRepository t, TenantScope sc,
   PatientRepository pa, AppUserRepository u, br.com.cliniccare.service.TenantPlanService ps, UnitRepository units,
   @Value("${app.billing.simulation:false}") boolean billingSimulation, br.com.cliniccare.service.AuditService audit) {
  plans=p; subscriptions=s; tenants=t; scope=sc; patients=pa; users=u; planService=ps; this.units=units; this.billingSimulation=billingSimulation; this.audit=audit;
 }
 @GetMapping("/plans") public List<Map<String,Object>> plans(){
  return plans.findAllByActiveTrueOrderByMonthlyPriceAsc().stream().map(p->planView(p)).toList();
 }
 private Map<String,Object> planView(Plan p){Map<String,Object> m=new LinkedHashMap<>();m.put("id",p.getId());m.put("code",p.getCode());m.put("name",p.getName());m.put("description",p.getDescription()==null?"":p.getDescription());m.put("monthlyPrice",p.getMonthlyPrice());m.put("annualPrice",p.getAnnualPrice());m.put("maxUsers",p.getMaxUsers());m.put("maxPatients",p.getMaxPatients());m.put("maxProfessionals",p.getMaxProfessionals());m.put("features",p.getFeatures());return m;}
 @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'CLINIC_READ')")
 @GetMapping("/features") public Map<String,Object> features(){Plan p=planService.currentPlan();return planView(p);}
 @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'PLATFORM_READ')")
 @GetMapping("/subscription") @Transactional(readOnly=true) public Map<String,Object> subscription(){
  UUID tenant=TenantAccess.tenantId();scope.activate(tenant);Subscription s=subscriptions.findFirstByTenantIdOrderByCreatedAtDesc(tenant).orElseThrow(()->new NoSuchElementException("Assinatura não encontrada."));
  Plan p=plans.findById(s.getPlanId()).orElseThrow();Map<String,Object> result=new LinkedHashMap<>();result.put("id",s.getId());result.put("status",s.getStatus());result.put("startedAt",s.getStartedAt());result.put("dueDate",s.getDueDate());result.put("trialEndsAt",s.getTrialEndsAt()==null?"":s.getTrialEndsAt());result.put("trialExpired","TRIAL".equals(s.getStatus())&&s.getTrialEndsAt()!=null&&s.getTrialEndsAt().isBefore(LocalDate.now()));result.put("billingSimulation",billingSimulation);result.put("cancellationRequested","CANCEL_REQUESTED".equals(s.getStatus()));result.put("plan",planView(p));return result;
 }
 @org.springframework.security.access.prepost.PreAuthorize("hasRole('CLINIC_OWNER')")
 @PostMapping("/subscription/plan") @Transactional public Map<String,Object> changePlan(@RequestBody Map<String,String> body){
  if(!billingSimulation)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN,"A troca de plano exige checkout/pagamento, que ainda não está configurado neste ambiente.");
  UUID tenant=TenantAccess.tenantId();scope.activate(tenant);String code=body==null?null:body.get("planCode");Plan target=plans.findByCodeAndActiveTrue(code==null?"":code.trim().toUpperCase(Locale.ROOT)).orElseThrow(()->new IllegalArgumentException("Plano não encontrado."));
  long currentProfessionals=users.findAllByTenantIdOrderByFullNameAsc(tenant).stream().filter(AppUser::isActive).filter(u->isProfessional(u)).count();
  if(currentProfessionals>target.getMaxProfessionals())throw new IllegalArgumentException("O número atual de profissionais ("+currentProfessionals+") excede o limite do plano selecionado ("+target.getMaxProfessionals()+"). Desative profissionais excedentes antes do downgrade.");
  long currentUnits=units.findAllByTenantIdOrderByNameAsc(tenant).stream().filter(Unit::isActive).count();
  long maxUnits=maxUnits(target);
  if(currentUnits>maxUnits)throw new IllegalArgumentException("O número atual de unidades ativas ("+currentUnits+") excede o limite do plano selecionado ("+maxUnits+"). Desative unidades excedentes antes do downgrade.");
  Subscription sub=subscriptions.findFirstByTenantIdOrderByCreatedAtDesc(tenant).orElseThrow();sub.setPlanId(target.getId());audit.log(tenant,TenantAccess.userId(),"PLAN_CHANGED","SUBSCRIPTION",sub.getId(),Map.of("plan",target.getCode()));
  return Map.of("mensagem","Plano atualizado. A cobrança permanece simulada neste MVP.","plan",target.getName(),"monthlyPrice",target.getMonthlyPrice());
 }
 private long maxUnits(Plan plan){com.fasterxml.jackson.databind.JsonNode f=plan.getFeatures();if(f!=null){if(f.hasNonNull("maxUnits"))return f.path("maxUnits").asLong(1);if(f.hasNonNull("max_units"))return f.path("max_units").asLong(1);if(f.path("multiunidade").asBoolean(false))return 5;}return 1;}
 private boolean isProfessional(AppUser user){return "THERAPIST".equals(user.getRole())||(("STAFF".equals(user.getRole())||"CLINIC_OWNER".equals(user.getRole()))&&user.getSpecialtyCode()!=null&&!user.getSpecialtyCode().isBlank());}
 @org.springframework.security.access.prepost.PreAuthorize("hasRole('CLINIC_OWNER')")
 @PostMapping("/billing/simulate-payment") @Transactional public Map<String,Object> simulatePayment(){
  if(!billingSimulation)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN,"A simulação de pagamento está desativada neste ambiente.");
  UUID tenant=TenantAccess.tenantId();scope.activate(tenant);Subscription s=subscriptions.findFirstByTenantIdOrderByCreatedAtDesc(tenant).orElseThrow();s.setStatus("ACTIVE");audit.log(tenant,TenantAccess.userId(),"SUBSCRIPTION_PAYMENT_SIMULATED","SUBSCRIPTION",s.getId(),Map.of());LocalDate base=s.getDueDate()==null||s.getDueDate().isBefore(LocalDate.now())?LocalDate.now():s.getDueDate();s.setDueDate(base.plusDays(30));return Map.of("mensagem","Pagamento simulado com sucesso.","status",s.getStatus(),"dueDate",s.getDueDate());
 }
 @org.springframework.security.access.prepost.PreAuthorize("hasRole('CLINIC_OWNER')")
 @PostMapping("/subscription/cancel") @Transactional public Map<String,String> cancel(){
  UUID tenant=TenantAccess.tenantId();scope.activate(tenant);Subscription s=subscriptions.findFirstByTenantIdOrderByCreatedAtDesc(tenant).orElseThrow();
  if(!Set.of("TRIAL","ACTIVE","PAST_DUE").contains(s.getStatus()))throw new IllegalArgumentException("Assinatura não cancelável neste estado.");
  s.setStatus("CANCEL_REQUESTED");s.setCanceledAt(Instant.now());audit.log(tenant,TenantAccess.userId(),"SUBSCRIPTION_CANCEL_REQUESTED","SUBSCRIPTION",s.getId(),Map.of());return Map.of("status",s.getStatus(),"mensagem","Cancelamento solicitado. O acesso permanece disponível até o fim do período contratado.");
 }
}
