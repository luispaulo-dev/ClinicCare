-- Convites de funcionário: o token é armazenado somente como hash, é de uso único
-- e fica permanentemente vinculado a uma clínica e função escolhida pela gestão.
CREATE TABLE team_invitations (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
  role VARCHAR(40) NOT NULL CHECK (role IN ('CLINIC_ADMIN','COORDINATOR','THERAPIST','RECEPTIONIST','STAFF')),
  token_hash VARCHAR(64) NOT NULL UNIQUE,
  created_by UUID NOT NULL REFERENCES app_users(id),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  expires_at TIMESTAMPTZ NOT NULL,
  used_at TIMESTAMPTZ,
  revoked_at TIMESTAMPTZ
);
CREATE INDEX idx_team_invitations_tenant_active ON team_invitations(tenant_id, expires_at)
  WHERE used_at IS NULL AND revoked_at IS NULL;

CREATE OR REPLACE FUNCTION app_current_invitation_hash() RETURNS TEXT
LANGUAGE SQL STABLE AS $$
  SELECT NULLIF(current_setting('app.invitation_hash', true), '')
$$;

ALTER TABLE team_invitations ENABLE ROW LEVEL SECURITY;
ALTER TABLE team_invitations FORCE ROW LEVEL SECURITY;
CREATE POLICY team_invitation_tenant_or_token ON team_invitations
  USING (tenant_id = app_current_tenant() OR token_hash = app_current_invitation_hash())
  WITH CHECK (tenant_id = app_current_tenant());
