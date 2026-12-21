-- Confirmação de e-mail: marca quando a conta confirmou o endereço e
-- guarda os tokens de uso único (só o hash, igual a refresh e convite).
-- Contas que já existem entram como confirmadas para ninguém ficar trancado.
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS email_verified_at TIMESTAMPTZ;
UPDATE app_users SET email_verified_at = COALESCE(created_at, now()) WHERE email_verified_at IS NULL;

CREATE TABLE IF NOT EXISTS auth_email_tokens (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
  purpose VARCHAR(30) NOT NULL CHECK (purpose IN ('EMAIL_CONFIRMATION','PASSWORD_RESET')),
  token_hash VARCHAR(64) NOT NULL UNIQUE,
  expires_at TIMESTAMPTZ NOT NULL,
  used_at TIMESTAMPTZ,
  revoked_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_auth_email_tokens_user ON auth_email_tokens(user_id, purpose);

-- Mesmo padrão dos grants mínimos: o runtime não apaga token de e-mail.
DO $$
BEGIN
  IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'cliniccare_app') THEN
    REVOKE DELETE ON auth_email_tokens FROM cliniccare_app;
  END IF;
END $$;
