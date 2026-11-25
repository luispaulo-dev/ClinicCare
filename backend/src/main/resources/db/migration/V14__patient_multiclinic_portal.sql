-- Conta única do paciente com cadastros clínicos independentes por clínica.
-- O app_user mantém tenant_id/patient_id como clínica padrão para compatibilidade;
-- a tabela abaixo autoriza os demais contextos de portal sem compartilhar prontuários.
ALTER TABLE refresh_tokens ADD COLUMN IF NOT EXISTS tenant_id UUID REFERENCES tenants(id);
ALTER TABLE refresh_tokens ADD COLUMN IF NOT EXISTS patient_id UUID REFERENCES patients(id);

CREATE TABLE patient_portal_memberships (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
  patient_id UUID NOT NULL REFERENCES patients(id) ON DELETE CASCADE,
  user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT uq_patient_portal_membership_tenant_user UNIQUE (tenant_id, user_id),
  CONSTRAINT uq_patient_portal_membership_tenant_patient UNIQUE (tenant_id, patient_id)
);
CREATE INDEX idx_patient_portal_memberships_user ON patient_portal_memberships(user_id, created_at);

-- Migra as contas de portal já existentes sem alterar os dados dos pacientes.
INSERT INTO patient_portal_memberships(tenant_id, patient_id, user_id)
SELECT tenant_id, patient_id, id
FROM app_users
WHERE role = 'PATIENT' AND tenant_id IS NOT NULL AND patient_id IS NOT NULL
ON CONFLICT DO NOTHING;

-- Preserva o contexto atual nos refresh tokens antigos.
UPDATE refresh_tokens rt
SET tenant_id = u.tenant_id, patient_id = u.patient_id
FROM app_users u
WHERE u.id = rt.user_id AND rt.tenant_id IS NULL;

CREATE OR REPLACE FUNCTION app_current_user() RETURNS UUID
LANGUAGE SQL STABLE AS $$
  SELECT NULLIF(current_setting('app.user_id', true), '')::uuid
$$;

ALTER TABLE patient_portal_memberships ENABLE ROW LEVEL SECURITY;
ALTER TABLE patient_portal_memberships FORCE ROW LEVEL SECURITY;
CREATE POLICY patient_portal_membership_access ON patient_portal_memberships
USING (tenant_id = app_current_tenant() OR user_id = app_current_user())
WITH CHECK (tenant_id = app_current_tenant() AND user_id = app_current_user());
