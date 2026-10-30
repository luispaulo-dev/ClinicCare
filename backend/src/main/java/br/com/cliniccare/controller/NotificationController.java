package br.com.cliniccare.controller;
import br.com.cliniccare.domain.Notification; import br.com.cliniccare.repository.NotificationRepository; import br.com.cliniccare.tenant.*;
import org.springframework.transaction.annotation.Transactional; import org.springframework.web.bind.annotation.*; import java.time.Instant; import java.util.*;
@RestController @RequestMapping("/api/notifications")
public class NotificationController {
 private final NotificationRepository repo;private final TenantScope scope;public NotificationController(NotificationRepository r,TenantScope s){repo=r;scope=s;}
 @GetMapping @Transactional(readOnly=true) @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'NOTIFICATIONS_READ')") public List<Notification> list(){UUID t=TenantAccess.tenantId();scope.activate(t);return repo.findAllByTenantIdAndUserIdOrderByCreatedAtDesc(t,TenantAccess.userId());}
 @PatchMapping("/{id}/read") @Transactional @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'NOTIFICATIONS_READ')") public Map<String,String> read(@PathVariable UUID id){UUID t=TenantAccess.tenantId();scope.activate(t);Notification n=repo.findById(id).filter(x->t.equals(x.getTenantId())&&(x.getUserId()==null||TenantAccess.userId().equals(x.getUserId()))).orElseThrow(()->new NoSuchElementException("Notificação não encontrada."));n.setReadAt(Instant.now());return Map.of("status","READ");}
 @PostMapping("/read-all") @Transactional @org.springframework.security.access.prepost.PreAuthorize("@permissionGuard.allowed(authentication, 'NOTIFICATIONS_READ')") public Map<String,Integer> readAll(){UUID t=TenantAccess.tenantId();scope.activate(t);List<Notification> ns=repo.findAllByTenantIdAndUserIdOrderByCreatedAtDesc(t,TenantAccess.userId());ns.stream().filter(n->n.getReadAt()==null).forEach(n->n.setReadAt(Instant.now()));return Map.of("updated",ns.size());}
}
