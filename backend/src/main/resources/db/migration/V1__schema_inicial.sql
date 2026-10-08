CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE TABLE tenants (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(), name VARCHAR(180) NOT NULL, slug VARCHAR(180) NOT NULL UNIQUE,
  document_number VARCHAR(20), email VARCHAR(180) NOT NULL, phone VARCHAR(30), status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE plans (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(), code VARCHAR(30) NOT NULL UNIQUE, name VARCHAR(80) NOT NULL,
  description TEXT, monthly_price NUMERIC(12,2) NOT NULL, max_users INTEGER NOT NULL, max_patients INTEGER NOT NULL,
  features JSONB NOT NULL DEFAULT '{}'::jsonb, active BOOLEAN NOT NULL DEFAULT TRUE, created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE subscriptions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(), tenant_id UUID NOT NULL REFERENCES tenants(id), plan_id UUID NOT NULL REFERENCES plans(id),
  status VARCHAR(30) NOT NULL DEFAULT 'TRIAL', started_at DATE NOT NULL DEFAULT CURRENT_DATE,
  due_date DATE NOT NULL DEFAULT (CURRENT_DATE + 14), trial_ends_at DATE, canceled_at TIMESTAMPTZ,
  billing_reference VARCHAR(120), created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_subscriptions_tenant ON subscriptions(tenant_id);
CREATE TABLE app_users (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(), tenant_id UUID REFERENCES tenants(id), patient_id UUID,
  full_name VARCHAR(180) NOT NULL, email VARCHAR(180) NOT NULL UNIQUE, password_hash VARCHAR(255) NOT NULL,
  role VARCHAR(40) NOT NULL, specialty_code VARCHAR(30), active BOOLEAN NOT NULL DEFAULT TRUE,
  must_change_password BOOLEAN NOT NULL DEFAULT FALSE, last_login_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_app_users_tenant ON app_users(tenant_id);
CREATE TABLE refresh_tokens (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(), user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
  token_hash VARCHAR(128) NOT NULL UNIQUE, expires_at TIMESTAMPTZ NOT NULL, revoked_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE units (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(), tenant_id UUID NOT NULL REFERENCES tenants(id), name VARCHAR(120) NOT NULL,
  address TEXT, phone VARCHAR(30), active BOOLEAN NOT NULL DEFAULT TRUE, created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE sectors (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(), tenant_id UUID NOT NULL REFERENCES tenants(id), name VARCHAR(120) NOT NULL,
  description TEXT, active BOOLEAN NOT NULL DEFAULT TRUE, created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE specialties (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(), tenant_id UUID NOT NULL REFERENCES tenants(id), code VARCHAR(30) NOT NULL,
  name VARCHAR(100) NOT NULL, active BOOLEAN NOT NULL DEFAULT TRUE, created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now(), UNIQUE(tenant_id, code)
);
CREATE TABLE patients (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(), tenant_id UUID NOT NULL REFERENCES tenants(id), full_name VARCHAR(180) NOT NULL,
  social_name VARCHAR(180), email VARCHAR(180), phone VARCHAR(30), birth_date DATE, document_number VARCHAR(20),
  gender VARCHAR(40), address JSONB NOT NULL DEFAULT '{}'::jsonb, emergency_contact JSONB NOT NULL DEFAULT '{}'::jsonb,
  notes TEXT, status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE', lgpd_consent BOOLEAN NOT NULL DEFAULT FALSE,
  consent_at TIMESTAMPTZ, guardian_name VARCHAR(180), guardian_document VARCHAR(20), created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_patients_tenant_name ON patients(tenant_id, full_name);
CREATE INDEX idx_patients_tenant_email ON patients(tenant_id, email);
ALTER TABLE app_users ADD CONSTRAINT fk_app_users_patient FOREIGN KEY(patient_id) REFERENCES patients(id) ON DELETE SET NULL;
CREATE TABLE patient_provider_links (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(), tenant_id UUID NOT NULL REFERENCES tenants(id), patient_id UUID NOT NULL REFERENCES patients(id) ON DELETE CASCADE,
  user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE, created_at TIMESTAMPTZ NOT NULL DEFAULT now(), UNIQUE(tenant_id, patient_id, user_id)
);
CREATE TABLE appointments (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(), tenant_id UUID NOT NULL REFERENCES tenants(id), patient_id UUID NOT NULL REFERENCES patients(id),
  therapist_id UUID NOT NULL REFERENCES app_users(id), unit_id UUID REFERENCES units(id), room VARCHAR(80), specialty_code VARCHAR(30),
  title VARCHAR(180) NOT NULL, description TEXT, starts_at TIMESTAMPTZ NOT NULL, ends_at TIMESTAMPTZ NOT NULL,
  status VARCHAR(30) NOT NULL DEFAULT 'SCHEDULED', recurrence_group UUID, recurrence_rule VARCHAR(255),
  price NUMERIC(12,2), created_by UUID REFERENCES app_users(id), created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  CHECK(ends_at > starts_at)
);
CREATE INDEX idx_appointments_tenant_time ON appointments(tenant_id, starts_at, ends_at);
CREATE INDEX idx_appointments_patient ON appointments(tenant_id, patient_id);
CREATE TABLE clinical_records (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(), tenant_id UUID NOT NULL REFERENCES tenants(id), patient_id UUID NOT NULL REFERENCES patients(id),
  appointment_id UUID REFERENCES appointments(id) ON DELETE SET NULL, author_id UUID NOT NULL REFERENCES app_users(id),
  specialty_code VARCHAR(30), template_code VARCHAR(60), title VARCHAR(180) NOT NULL, content JSONB NOT NULL DEFAULT '{}'::jsonb,
  record_type VARCHAR(40) NOT NULL DEFAULT 'EVOLUTION', status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
  signed_at TIMESTAMPTZ, signature_hash VARCHAR(128), created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_clinical_records_patient ON clinical_records(tenant_id, patient_id, created_at DESC);
CREATE TABLE clinical_attachments (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(), tenant_id UUID NOT NULL REFERENCES tenants(id), clinical_record_id UUID NOT NULL REFERENCES clinical_records(id) ON DELETE CASCADE,
  original_name VARCHAR(255) NOT NULL, stored_name VARCHAR(255) NOT NULL, content_type VARCHAR(120), size_bytes BIGINT NOT NULL,
  storage_path TEXT NOT NULL, uploaded_by UUID NOT NULL REFERENCES app_users(id), created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE cost_centers (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(), tenant_id UUID NOT NULL REFERENCES tenants(id), name VARCHAR(120) NOT NULL,
  code VARCHAR(30), active BOOLEAN NOT NULL DEFAULT TRUE, created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE financial_entries (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(), tenant_id UUID NOT NULL REFERENCES tenants(id), entry_type VARCHAR(20) NOT NULL,
  description VARCHAR(255) NOT NULL, category VARCHAR(100), amount NUMERIC(12,2) NOT NULL CHECK(amount >= 0),
  due_date DATE NOT NULL, paid_at DATE, status VARCHAR(30) NOT NULL DEFAULT 'PENDING', patient_id UUID REFERENCES patients(id),
  cost_center_id UUID REFERENCES cost_centers(id), payment_method VARCHAR(40), notes TEXT,
  created_by UUID REFERENCES app_users(id), created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_financial_tenant_due ON financial_entries(tenant_id, due_date, status);
CREATE TABLE notifications (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(), tenant_id UUID NOT NULL REFERENCES tenants(id), user_id UUID REFERENCES app_users(id),
  channel VARCHAR(20) NOT NULL DEFAULT 'IN_APP', title VARCHAR(180) NOT NULL, message TEXT NOT NULL,
  notification_type VARCHAR(50), read_at TIMESTAMPTZ, scheduled_for TIMESTAMPTZ, sent_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE audit_events (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(), tenant_id UUID REFERENCES tenants(id), actor_id UUID REFERENCES app_users(id),
  action VARCHAR(100) NOT NULL, resource_type VARCHAR(80) NOT NULL, resource_id UUID, ip_address VARCHAR(64),
  metadata JSONB NOT NULL DEFAULT '{}'::jsonb, created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE consents (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(), tenant_id UUID NOT NULL REFERENCES tenants(id), patient_id UUID NOT NULL REFERENCES patients(id) ON DELETE CASCADE,
  consent_type VARCHAR(80) NOT NULL, version VARCHAR(30) NOT NULL, accepted BOOLEAN NOT NULL, accepted_at TIMESTAMPTZ,
  revoked_at TIMESTAMPTZ, ip_address VARCHAR(64), created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE catalog_records (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(), tenant_id UUID NOT NULL REFERENCES tenants(id), category VARCHAR(60) NOT NULL,
  name VARCHAR(180) NOT NULL, payload JSONB NOT NULL DEFAULT '{}'::jsonb, active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_catalog_tenant_category ON catalog_records(tenant_id, category);

INSERT INTO plans(code,name,description,monthly_price,max_users,max_patients,features) VALUES
('BASIC','Básico','Para clínicas em início de operação',99.90,3,150,'{"agenda":true,"prontuario":true,"portal":false,"relatorios":false}'::jsonb),
('PRO','Profissional','Para clínicas em crescimento',249.90,12,1000,'{"agenda":true,"prontuario":true,"portal":true,"relatorios":true,"financeiro":true}'::jsonb),
('ENTERPRISE','Enterprise','Para operações com múltiplas unidades',699.90,100,10000,'{"agenda":true,"prontuario":true,"portal":true,"relatorios":true,"financeiro":true,"multiunidade":true,"api":true}'::jsonb);

-- RLS preparado: as tabelas de domínio usam app.tenant_id, configurado dentro da transação pelo backend.
CREATE OR REPLACE FUNCTION app_current_tenant() RETURNS UUID LANGUAGE SQL STABLE AS $$
  SELECT NULLIF(current_setting('app.tenant_id', true), '')::uuid
$$;
DO $$ DECLARE t TEXT; BEGIN
  FOREACH t IN ARRAY ARRAY['subscriptions','units','sectors','specialties','patients','patient_provider_links','appointments','clinical_records','clinical_attachments','cost_centers','financial_entries','notifications','catalog_records'] LOOP
    EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY', t);
    EXECUTE format('CREATE POLICY tenant_isolation_%I ON %I USING (tenant_id = app_current_tenant()) WITH CHECK (tenant_id = app_current_tenant())', t, t);
  END LOOP;
END $$;
