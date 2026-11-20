-- Conta demonstrativa adicional para acesso ao portal do paciente.
-- Credenciais: paciente@teste.demo / Senha12345
-- Todos os dados são fictícios e exclusivos do ambiente local.

ALTER TABLE patients NO FORCE ROW LEVEL SECURITY;
ALTER TABLE patient_provider_links NO FORCE ROW LEVEL SECURITY;

INSERT INTO patients (
  id, tenant_id, full_name, email, phone, birth_date, gender,
  address, emergency_contact, notes, status, lgpd_consent, consent_at
) VALUES (
  '50000000-0000-4000-8000-000000000003',
  '10000000-0000-4000-8000-000000000001',
  'Paciente de Teste',
  'paciente@teste.demo',
  '(11) 90000-0003',
  DATE '1995-05-15',
  'Não informado',
  jsonb_build_object('cidade','Jundiaí','estado','SP','bairro','Centro'),
  '{}'::jsonb,
  'Paciente fictício criado para validar o acesso ao portal do paciente.',
  'ACTIVE', TRUE, now()
)
ON CONFLICT (id) DO NOTHING;

INSERT INTO app_users (
  id, tenant_id, patient_id, full_name, email, password_hash,
  role, active, must_change_password
) VALUES (
  '30000000-0000-4000-8000-000000000005',
  '10000000-0000-4000-8000-000000000001',
  '50000000-0000-4000-8000-000000000003',
  'Paciente de Teste - Portal',
  'paciente@teste.demo',
  crypt('Senha12345', gen_salt('bf', 12)),
  'PATIENT', TRUE, FALSE
)
ON CONFLICT (email) DO NOTHING;

INSERT INTO patient_provider_links (id, tenant_id, patient_id, user_id)
VALUES (
  '43000000-0000-4000-8000-000000000003',
  '10000000-0000-4000-8000-000000000001',
  '50000000-0000-4000-8000-000000000003',
  '30000000-0000-4000-8000-000000000002'
)
ON CONFLICT (tenant_id, patient_id, user_id) DO NOTHING;

ALTER TABLE patients FORCE ROW LEVEL SECURITY;
ALTER TABLE patient_provider_links FORCE ROW LEVEL SECURITY;
