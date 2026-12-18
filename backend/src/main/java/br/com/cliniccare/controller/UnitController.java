package br.com.cliniccare.controller;
import br.com.cliniccare.domain.Unit; import br.com.cliniccare.repository.UnitRepository; import br.com.cliniccare.tenant.*;
import jakarta.validation.constraints.*; import org.springframework.transaction.annotation.Transactional; import org.springframework.web.bind.annotation.*; import java.util.*;
@RestController @RequestMapping("/api/units")
public class UnitController {
 private final UnitRepository repo;private final TenantScope scope;private final br.com.cliniccare.service.TenantPlanService planService;public UnitController(UnitRepository r,TenantScope s,br.com.cliniccare.service.TenantPlanService ps){repo=r;scope=s;planService=ps;}
 public record UnitRequest(@NotBlank String name,String address,String phone,Boolean active){}
 @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'CATALOG_READ')")
 @GetMapping @Transactional(readOnly=true) public List<Unit> list(){planService.requireFeature("agenda","Assinatura ativa");UUID t=TenantAccess.tenantId();scope.activate(t);return repo.findAllByTenantIdOrderByNameAsc(t);}
 @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'CATALOG_WRITE')")
 @PostMapping @Transactional public Unit create(@RequestBody @jakarta.validation.Valid UnitRequest r){planService.requireFeature("agenda","Assinatura ativa");UUID t=TenantAccess.tenantId();scope.activate(t);if(!planService.hasFeature("multiunidade")&&!repo.findAllByTenantIdOrderByNameAsc(t).isEmpty())throw new org.springframework.security.access.AccessDeniedException("O plano atual permite apenas uma unidade. Faça upgrade para cadastrar outra.");Unit u=new Unit();u.setTenantId(t);apply(u,r);return repo.save(u);}
 @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'CATALOG_WRITE')")
 @PutMapping("/{id}") @Transactional public Unit update(@PathVariable UUID id,@RequestBody @jakarta.validation.Valid UnitRequest r){planService.requireFeature("agenda","Assinatura ativa");UUID t=TenantAccess.tenantId();scope.activate(t);Unit u=repo.findByIdAndTenantId(id,t).orElseThrow(()->new NoSuchElementException("Unidade não encontrada."));apply(u,r);return repo.save(u);}
 private void apply(Unit u,UnitRequest r){u.setName(r.name().trim());u.setAddress(r.address());u.setPhone(r.phone());if(r.active()!=null)u.setActive(r.active());}
}
