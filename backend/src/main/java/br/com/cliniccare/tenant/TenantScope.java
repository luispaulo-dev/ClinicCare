package br.com.cliniccare.tenant;

import jakarta.persistence.EntityManager;
import org.hibernate.Session;
import org.springframework.stereotype.Component;
import java.sql.PreparedStatement;
import java.util.UUID;

@Component
public class TenantScope {
 private final EntityManager entityManager;
 public TenantScope(EntityManager entityManager){this.entityManager=entityManager;}
 public void activate(UUID tenantId){
  if(tenantId==null) throw new org.springframework.security.access.AccessDeniedException("Tenant não identificado.");
  entityManager.unwrap(Session.class).doWork(connection->{
   try(PreparedStatement ps=connection.prepareStatement("select set_config('app.tenant_id', ?, true), set_config('app.user_id', '', true), set_config('app.invitation_hash', '', true), set_config('app.portal_code_hash', '', true)")){ps.setString(1,tenantId.toString());ps.execute();}
  });
 }
 public void activateForUser(UUID tenantId, UUID userId){
  if(tenantId==null || userId==null) throw new org.springframework.security.access.AccessDeniedException("Contexto de usuário e clínica não identificado.");
  entityManager.unwrap(Session.class).doWork(connection->{
   try(PreparedStatement ps=connection.prepareStatement("select set_config('app.tenant_id', ?, true), set_config('app.user_id', ?, true), set_config('app.invitation_hash', '', true), set_config('app.portal_code_hash', '', true)")){ps.setString(1,tenantId.toString());ps.setString(2,userId.toString());ps.execute();}
  });
 }
 /** Contexto limitado para consultar um convite público pelo hash. As gravações continuam exigindo tenant ativo. */
 public void activateInvitationLookup(String tokenHash){
  if(tokenHash==null || tokenHash.isBlank()) throw new IllegalArgumentException("Convite inválido.");
  entityManager.unwrap(Session.class).doWork(connection->{
   try(PreparedStatement ps=connection.prepareStatement("select set_config('app.tenant_id', '', true), set_config('app.user_id', '', true), set_config('app.invitation_hash', ?, true), set_config('app.portal_code_hash', '', true)")){ps.setString(1,tokenHash);ps.execute();}
  });
 }
 /** Consulta pública restrita a um código de vínculo de portal, sempre pelo hash. */
 public void activatePortalCodeLookup(String tokenHash){
  if(tokenHash==null || tokenHash.isBlank()) throw new IllegalArgumentException("Código de vínculo inválido.");
  entityManager.unwrap(Session.class).doWork(connection->{
   try(PreparedStatement ps=connection.prepareStatement("select set_config('app.tenant_id', '', true), set_config('app.user_id', '', true), set_config('app.invitation_hash', '', true), set_config('app.portal_code_hash', ?, true)")){ps.setString(1,tokenHash);ps.execute();}
  });
 }
}
