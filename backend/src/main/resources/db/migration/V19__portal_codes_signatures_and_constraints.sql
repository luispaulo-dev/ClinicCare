-- ClinicCare v21.6: vínculo de portal com código de uso único e integridade de agenda/prontuário.
ALTER TABLE clinical_records
  ADD COLUMN IF NOT EXISTS signed_by UUID REFERENCES app_users(id);

CREATE TABLE IF NOT EXISTS patient_portal_link_codes (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
  patient_id UUID NOT NULL REFERENCES patients(id) ON DELETE CASCADE,
  token_hash VARCHAR(64) NOT NULL UNIQUE,
  created_by UUID NOT NULL REFERENCES app_users(id),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  expires_at TIMESTAMPTZ NOT NULL,
  used_at TIMESTAMPTZ,
  revoked_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_patient_portal_link_codes_active
  ON patient_portal_link_codes(tenant_id, patient_id, expires_at)
  WHERE used_at IS NULL AND revoked_at IS NULL;

CREATE OR REPLACE FUNCTION app_current_portal_code_hash() RETURNS TEXT
LANGUAGE SQL STABLE AS $$ SELECT NULLIF(current_setting('app.portal_code_hash', true), '') $$;
ALTER TABLE patient_portal_link_codes ENABLE ROW LEVEL SECURITY;
ALTER TABLE patient_portal_link_codes FORCE ROW LEVEL SECURITY;
CREATE POLICY patient_portal_link_code_tenant_or_token ON patient_portal_link_codes
  USING (tenant_id = app_current_tenant() OR token_hash = app_current_portal_code_hash())
  WITH CHECK (tenant_id = app_current_tenant());

-- Diagnóstico explícito para não falhar com uma mensagem opaca durante o deploy.
DO $$
BEGIN
  IF EXISTS (SELECT 1 FROM patients WHERE email IS NOT NULL AND status <> 'ANONYMIZED'
             GROUP BY tenant_id, lower(email) HAVING count(*) > 1) THEN
    RAISE EXCEPTION 'V19: existem pacientes com e-mail duplicado dentro da mesma clínica. Corrija os cadastros antes de aplicar a migração.';
  END IF;
  IF EXISTS (SELECT 1 FROM appointments a JOIN appointments b
             ON a.tenant_id=b.tenant_id AND a.id < b.id AND a.therapist_id=b.therapist_id
             AND a.starts_at < b.ends_at AND a.ends_at > b.starts_at
             WHERE a.status NOT IN ('CANCELED','CANCELED_BY_PROFESSIONAL','NO_SHOW','NO_SHOW_NOTICE')
               AND b.status NOT IN ('CANCELED','CANCELED_BY_PROFESSIONAL','NO_SHOW','NO_SHOW_NOTICE')) THEN
    RAISE EXCEPTION 'V19: existem horários sobrepostos para o mesmo profissional. Corrija a agenda antes de aplicar a migração.';
  END IF;
  IF EXISTS (SELECT 1 FROM appointments a JOIN appointments b
             ON a.tenant_id=b.tenant_id AND a.id < b.id AND a.patient_id=b.patient_id
             AND a.starts_at < b.ends_at AND a.ends_at > b.starts_at
             WHERE a.status NOT IN ('CANCELED','CANCELED_BY_PROFESSIONAL','NO_SHOW','NO_SHOW_NOTICE')
               AND b.status NOT IN ('CANCELED','CANCELED_BY_PROFESSIONAL','NO_SHOW','NO_SHOW_NOTICE')) THEN
    RAISE EXCEPTION 'V19: existem horários sobrepostos para o mesmo paciente. Corrija a agenda antes de aplicar a migração.';
  END IF;
END $$;

-- Rejeita duplicidade de e-mail dentro da mesma clínica sem impedir paciente sem e-mail.
CREATE UNIQUE INDEX IF NOT EXISTS ux_patients_tenant_email_ci
  ON patients(tenant_id, lower(email))
  WHERE email IS NOT NULL AND status <> 'ANONYMIZED';

-- Bloqueia sobreposição para o mesmo profissional ou paciente mesmo em requisições concorrentes.
CREATE EXTENSION IF NOT EXISTS btree_gist;
ALTER TABLE appointments
  ADD CONSTRAINT ex_appointments_professional_no_overlap
  EXCLUDE USING gist (tenant_id WITH =, therapist_id WITH =, tstzrange(starts_at, ends_at, '[)') WITH &&)
  WHERE (status NOT IN ('CANCELED','CANCELED_BY_PROFESSIONAL','NO_SHOW','NO_SHOW_NOTICE'));
ALTER TABLE appointments
  ADD CONSTRAINT ex_appointments_patient_no_overlap
  EXCLUDE USING gist (tenant_id WITH =, patient_id WITH =, tstzrange(starts_at, ends_at, '[)') WITH &&)
  WHERE (status NOT IN ('CANCELED','CANCELED_BY_PROFESSIONAL','NO_SHOW','NO_SHOW_NOTICE'));
