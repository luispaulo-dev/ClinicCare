package br.com.cliniccare.controller;
import br.com.cliniccare.domain.Tenant; import br.com.cliniccare.repository.TenantRepository; import br.com.cliniccare.tenant.TenantAccess;
import jakarta.validation.Valid; import jakarta.validation.constraints.*; import org.springframework.transaction.annotation.Transactional; import org.springframework.web.bind.annotation.*; import java.util.*; import java.util.Map;
@RestController @RequestMapping("/api/clinic")
public class ClinicController {
 private final TenantRepository repo; private final br.com.cliniccare.service.TenantPlanService planService; public ClinicController(TenantRepository r,br.com.cliniccare.service.TenantPlanService ps){repo=r;planService=ps;}
 public record ClinicUpdate(@NotBlank @Size(max=180) String name,@Email @NotBlank String email,String phone,String documentNumber){}
 @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'CLINIC_READ')")
 @GetMapping @Transactional(readOnly=true) public Map<String,Object> get(){Tenant t=repo.findById(TenantAccess.tenantId()).orElseThrow();return Map.of("id",t.getId(),"name",t.getName(),"slug",t.getSlug(),"email",t.getEmail(),"phone",t.getPhone()==null?"":t.getPhone(),"documentNumber",t.getDocumentNumber()==null?"":t.getDocumentNumber(),"status",t.getStatus(),"operatingMode",t.getOperatingMode(),"soloMode",t.isSoloMode());}
 @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'CLINIC_WRITE')")
 @PutMapping @Transactional public Map<String,Object> update(@Valid @RequestBody ClinicUpdate req){planService.requireFeature("agenda","Assinatura ativa");Tenant t=repo.findById(TenantAccess.tenantId()).orElseThrow();t.setName(req.name().trim());t.setEmail(req.email().trim().toLowerCase());t.setPhone(req.phone());t.setDocumentNumber(req.documentNumber());return get();}
}
