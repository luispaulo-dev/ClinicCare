package br.com.cliniccare.controller;
import br.com.cliniccare.domain.CatalogRecord; import br.com.cliniccare.repository.CatalogRecordRepository; import br.com.cliniccare.tenant.*;
import com.fasterxml.jackson.databind.JsonNode; import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import org.springframework.transaction.annotation.Transactional; import org.springframework.web.bind.annotation.*; import java.util.*;
@RestController @RequestMapping("/api/catalog")
public class CatalogController {
 private static final Set<String> CATEGORIES=Set.of("specialties","sectors","rooms","availability","clinical-templates","questionnaires","scales","communications","schedule-blocks");
 private final CatalogRecordRepository repo;private final TenantScope scope;private final br.com.cliniccare.service.TenantPlanService planService;public CatalogController(CatalogRecordRepository r,TenantScope s,br.com.cliniccare.service.TenantPlanService ps){repo=r;scope=s;planService=ps;}
 public record CatalogRequest(String name,JsonNode payload,Boolean active){}
 @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'CATALOG_READ')")
 @GetMapping("/{category}") @Transactional(readOnly=true) public List<CatalogRecord> list(@PathVariable String category){planService.requireFeature("agenda","Assinatura ativa");validate(category);UUID t=TenantAccess.tenantId();scope.activate(t);return repo.findAllByTenantIdAndCategoryOrderByNameAsc(t,category);}
 @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'CATALOG_WRITE')")
 @PostMapping("/{category}") @Transactional public CatalogRecord create(@PathVariable String category,@RequestBody CatalogRequest r){planService.requireFeature("agenda","Assinatura ativa");validate(category);if(r.name()==null||r.name().isBlank())throw new IllegalArgumentException("Informe o nome.");UUID t=TenantAccess.tenantId();scope.activate(t);CatalogRecord c=new CatalogRecord();c.setTenantId(t);c.setCategory(category);apply(c,r);return repo.save(c);}
 @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'CATALOG_WRITE')")
 @PutMapping("/{category}/{id}") @Transactional public CatalogRecord update(@PathVariable String category,@PathVariable UUID id,@RequestBody CatalogRequest r){planService.requireFeature("agenda","Assinatura ativa");validate(category);UUID t=TenantAccess.tenantId();scope.activate(t);CatalogRecord c=repo.findByIdAndTenantId(id,t).filter(x->category.equals(x.getCategory())).orElseThrow(()->new NoSuchElementException("Item não encontrado."));apply(c,r);return repo.save(c);}
 @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'CATALOG_WRITE')")
 @DeleteMapping("/{category}/{id}") @Transactional public Map<String,String> delete(@PathVariable String category,@PathVariable UUID id){planService.requireFeature("agenda","Assinatura ativa");validate(category);UUID t=TenantAccess.tenantId();scope.activate(t);CatalogRecord c=repo.findByIdAndTenantId(id,t).filter(x->category.equals(x.getCategory())).orElseThrow(()->new NoSuchElementException("Item não encontrado."));c.setActive(false);return Map.of("mensagem","Item desativado.");}
 private void validate(String c){if(!CATEGORIES.contains(c))throw new IllegalArgumentException("Categoria de cadastro não permitida.");}
 private void apply(CatalogRecord c,CatalogRequest r){if(r.name()!=null){if(r.name().isBlank()||r.name().trim().length()>180)throw new IllegalArgumentException("Informe um nome de até 180 caracteres.");c.setName(r.name().trim());}if(r.payload()!=null&&r.payload().toString().length()>20000)throw new IllegalArgumentException("A configuração do cadastro excede o tamanho permitido.");c.setPayload(r.payload()==null?JsonNodeFactory.instance.objectNode():r.payload());if(r.active()!=null)c.setActive(r.active());}
}
