-- Um único código de portal ativo por paciente: antes do índice, revoga
-- duplicados legados (mantém o mais recente) para a migration não falhar
-- em banco existente com códigos antigos ainda não revogados.
UPDATE patient_portal_link_codes c
   SET revoked_at = now()
 WHERE c.used_at IS NULL AND c.revoked_at IS NULL
   AND EXISTS (SELECT 1 FROM patient_portal_link_codes newer
                WHERE newer.tenant_id = c.tenant_id
                  AND newer.patient_id = c.patient_id
                  AND newer.used_at IS NULL AND newer.revoked_at IS NULL
                  AND (newer.created_at > c.created_at
                       OR (newer.created_at = c.created_at AND newer.id > c.id)));
CREATE UNIQUE INDEX IF NOT EXISTS uq_portal_code_active
  ON patient_portal_link_codes(tenant_id, patient_id)
  WHERE used_at IS NULL AND revoked_at IS NULL;
