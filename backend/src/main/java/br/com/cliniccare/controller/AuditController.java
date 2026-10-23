package br.com.cliniccare.controller;
import br.com.cliniccare.tenant.*; import org.springframework.jdbc.core.JdbcTemplate; import org.springframework.security.access.prepost.PreAuthorize; import org.springframework.transaction.annotation.Transactional; import org.springframework.web.bind.annotation.*; import java.util.*;
@RestController @RequestMapping("/api/audit")
public class AuditController {
 private final JdbcTemplate jdbc;private final TenantScope scope;public AuditController(JdbcTemplate j,TenantScope s){jdbc=j;scope=s;}
 @GetMapping @Transactional(readOnly=true) @PreAuthorize("@permissionGuard.allowed(authentication, 'LGPD_MANAGE')") public List<Map<String,Object>> list(@RequestParam(defaultValue="100") int limit){UUID t=TenantAccess.tenantId();scope.activate(t);int safe=Math.min(Math.max(limit,1),500);return jdbc.queryForList("SELECT id,actor_id,action,resource_type,resource_id,ip_address,metadata,created_at FROM audit_events WHERE tenant_id=? ORDER BY created_at DESC LIMIT ?",t,safe);}
}
