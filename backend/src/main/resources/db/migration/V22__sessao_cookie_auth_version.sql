-- Sessão em cookie HttpOnly (auditoria H12/M11): família de refresh com
-- teto absoluto de 30 dias e auth_version para revogar access token na hora
-- (logout, troca de senha e troca de clínica do portal).
ALTER TABLE refresh_tokens ADD COLUMN IF NOT EXISTS family_started_at TIMESTAMPTZ;
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS auth_version BIGINT NOT NULL DEFAULT 0;
