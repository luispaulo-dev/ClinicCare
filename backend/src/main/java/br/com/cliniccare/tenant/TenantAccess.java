package br.com.cliniccare.tenant;
import br.com.cliniccare.security.AuthPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import java.util.UUID;
public final class TenantAccess {
 private TenantAccess(){}
 public static AuthPrincipal principal(){ Authentication a=SecurityContextHolder.getContext().getAuthentication(); if(a==null || !(a.getPrincipal() instanceof AuthPrincipal p)) throw new org.springframework.security.access.AccessDeniedException("Sessão inválida."); return p; }
 public static UUID tenantId(){ UUID id=principal().tenantId(); if(id==null) throw new org.springframework.security.access.AccessDeniedException("Usuário sem clínica vinculada."); return id; }
 public static UUID userId(){return principal().userId();}
}
