package br.com.cliniccare.security;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import java.util.*;

/**
 * Matriz central de permissões (menor privilégio).
 * Admin/coordenação gerenciam operação e agenda, mas não acessam prontuário;
 * coordenação também não acessa financeiro, folha nem escrita de catálogos.
 * LGPD_MANAGE e PLATFORM_WRITE ficam restritos ao proprietário (via "*").
 */
@Component("permissionGuard")
public class PermissionGuard {
 private static final Map<String,Set<String>> ROLES=Map.ofEntries(
  Map.entry("CLINIC_OWNER",Set.of("*")),
  Map.entry("CLINIC_ADMIN",Set.of("CLINIC_READ","CLINIC_WRITE","TEAM_READ","TEAM_WRITE","PATIENTS_READ","PATIENTS_WRITE","APPOINTMENTS_READ","APPOINTMENTS_WRITE","FINANCE_READ","FINANCE_WRITE","REPORTS_READ","PAYROLL_READ","CATALOG_READ","CATALOG_WRITE","NOTIFICATIONS_READ","PLATFORM_READ","DASHBOARD_READ")),
  Map.entry("COORDINATOR",Set.of("CLINIC_READ","TEAM_READ","PATIENTS_READ","PATIENTS_WRITE","APPOINTMENTS_READ","APPOINTMENTS_WRITE","REPORTS_READ","CATALOG_READ","NOTIFICATIONS_READ","DASHBOARD_READ")),
  Map.entry("THERAPIST",Set.of("CLINIC_READ","PATIENTS_READ","APPOINTMENTS_READ","CLINICAL_READ","CLINICAL_WRITE","NOTIFICATIONS_READ","DASHBOARD_READ")),
  Map.entry("RECEPTIONIST",Set.of("CLINIC_READ","PATIENTS_READ","PATIENTS_WRITE","APPOINTMENTS_READ","APPOINTMENTS_WRITE","NOTIFICATIONS_READ","DASHBOARD_READ")),
  Map.entry("STAFF",Set.of("CLINIC_READ","APPOINTMENTS_READ","NOTIFICATIONS_READ")),
  Map.entry("PATIENT",Set.of("PORTAL_ACCESS")),
  Map.entry("SUPER_ADMIN",Set.of("*"))
 );
 public boolean allowed(Authentication authentication,String permission){if(authentication==null||!(authentication.getPrincipal() instanceof AuthPrincipal p))return false;Set<String> permissions=ROLES.getOrDefault(p.role(),Set.of());return permissions.contains("*")||permissions.contains(permission);}
 public boolean canSchedule(Authentication authentication){if(authentication==null||!(authentication.getPrincipal() instanceof AuthPrincipal p))return false;return Set.of("CLINIC_OWNER","CLINIC_ADMIN","COORDINATOR","RECEPTIONIST").contains(p.role());}
 public boolean canUpdateAppointmentStatus(Authentication authentication){if(authentication==null||!(authentication.getPrincipal() instanceof AuthPrincipal p))return false;return Set.of("CLINIC_OWNER","CLINIC_ADMIN","COORDINATOR","RECEPTIONIST","THERAPIST").contains(p.role());}
}
