-- ClinicCare v21.7: preços comerciais, colunas de segurança/LGPD, índices e grants mínimos.
-- As migrations de massa demo saíram de db/migration (ver db/demo); colunas que só
-- existiam na V11 demo precisam existir também em instalações sem seed.
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS profile_photo_path TEXT;
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS profile_photo_content_type VARCHAR(80);
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS password_changed_at TIMESTAMPTZ;

-- Evidência mínima de consentimento: origem, IP, ator que registrou e hash do texto aceito.
ALTER TABLE consents ADD COLUMN IF NOT EXISTS source VARCHAR(80);
ALTER TABLE consents ADD COLUMN IF NOT EXISTS text_hash VARCHAR(128);
ALTER TABLE consents ADD COLUMN IF NOT EXISTS recorded_by UUID REFERENCES app_users(id);

-- Preços de tabela (mensal / equivalente mensal no anual). Rede sem "api":
-- não há API pública documentada para vender neste momento.
UPDATE plans SET monthly_price = 79.00,  annual_price = 66.00  WHERE code = 'SOLO';
UPDATE plans SET monthly_price = 219.00, annual_price = 183.00 WHERE code = 'CONSULTORIO';
UPDATE plans SET monthly_price = 499.00, annual_price = 416.00 WHERE code = 'CLINICA';
UPDATE plans SET monthly_price = 999.00, annual_price = 833.00,
       features = jsonb_set(features, '{api}', 'false'::jsonb, true)
 WHERE code = 'REDE';

CREATE INDEX IF NOT EXISTS idx_refresh_tokens_user_active ON refresh_tokens(user_id) WHERE revoked_at IS NULL;
CREATE INDEX IF NOT EXISTS idx_audit_events_tenant_created ON audit_events(tenant_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_notifications_user_created ON notifications(user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_clinical_attachments_record ON clinical_attachments(clinical_record_id);
CREATE INDEX IF NOT EXISTS idx_patients_tenant_document ON patients(tenant_id, document_number);

-- CHECKs como NOT VALID: valem para escritas novas sem quebrar dados legados/demo.
DO $$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_appointments_price_non_negative') THEN
    ALTER TABLE appointments ADD CONSTRAINT ck_appointments_price_non_negative CHECK (price IS NULL OR price >= 0) NOT VALID;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_plans_prices_non_negative') THEN
    ALTER TABLE plans ADD CONSTRAINT ck_plans_prices_non_negative CHECK (monthly_price >= 0 AND (annual_price IS NULL OR annual_price >= 0)) NOT VALID;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_subscriptions_status') THEN
    ALTER TABLE subscriptions ADD CONSTRAINT ck_subscriptions_status
      CHECK (status IN ('TRIAL','ACTIVE','PAST_DUE','SUSPENDED','CANCEL_REQUESTED','CANCELED','EXPIRED')) NOT VALID;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_app_users_role') THEN
    ALTER TABLE app_users ADD CONSTRAINT ck_app_users_role
      CHECK (role IN ('SUPER_ADMIN','CLINIC_OWNER','CLINIC_ADMIN','COORDINATOR','THERAPIST','RECEPTIONIST','STAFF','PATIENT')) NOT VALID;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_patients_status') THEN
    ALTER TABLE patients ADD CONSTRAINT ck_patients_status
      CHECK (status IN ('ACTIVE','INACTIVE','ANONYMIZED')) NOT VALID;
  END IF;
END $$;

-- Grants mínimos do papel de runtime, quando ele existe (Compose/initdb o cria).
-- Auditoria append-only; planos somente leitura; clínicas sem DELETE pelo runtime.
DO $$ BEGIN
  IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'cliniccare_app') THEN
    REVOKE UPDATE, DELETE ON audit_events FROM cliniccare_app;
    GRANT SELECT, INSERT ON audit_events TO cliniccare_app;
    REVOKE INSERT, UPDATE, DELETE ON plans FROM cliniccare_app;
    GRANT SELECT ON plans TO cliniccare_app;
    REVOKE DELETE ON tenants FROM cliniccare_app;
  END IF;
END $$;
