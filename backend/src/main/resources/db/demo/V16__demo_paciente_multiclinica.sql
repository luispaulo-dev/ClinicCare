-- Vincula o paciente demonstrativo João às duas clínicas para validar o portal
-- multiclinica. A conta global e a senha permanecem as mesmas; apenas o cadastro
-- clínico local é criado na Clínica Horizonte, sem copiar prontuários ou consultas.
DO $$ BEGIN
  ALTER TABLE patients NO FORCE ROW LEVEL SECURITY;
  ALTER TABLE patient_portal_memberships NO FORCE ROW LEVEL SECURITY;
  ALTER TABLE consents NO FORCE ROW LEVEL SECURITY;
  ALTER TABLE patient_provider_links NO FORCE ROW LEVEL SECURITY;
  ALTER TABLE appointments NO FORCE ROW LEVEL SECURITY;
  ALTER TABLE financial_entries NO FORCE ROW LEVEL SECURITY;
END $$;

INSERT INTO patients (
  id, tenant_id, full_name, social_name, email, phone, birth_date, gender,
  address, emergency_contact, notes, status, lgpd_consent, consent_at
)
SELECT
  '50000000-0000-4000-8000-000000000099',
  '10000000-0000-4000-8000-000000000002',
  'João Pedro Almeida', NULL, 'joao.paciente@cliniccare.demo',
  '(11) 99999-1001', DATE '1992-04-18', 'Masculino',
  '{"cidade":"Jundiaí","estado":"SP","bairro":"Centro"}'::jsonb,
  '{}'::jsonb,
  'Cadastro local fictício para demonstrar o vínculo multiclinica do portal. Não contém prontuário copiado.',
  'ACTIVE', TRUE, now()
WHERE NOT EXISTS (
  SELECT 1 FROM patients existing
  WHERE existing.tenant_id = '10000000-0000-4000-8000-000000000002'
    AND lower(existing.email) = 'joao.paciente@cliniccare.demo'
)
ON CONFLICT (id) DO NOTHING;

-- Caso o seed já tenha criado um cadastro com este e-mail na clínica de destino,
-- reutiliza-o; caso contrário, usa o cadastro determinístico acima.
INSERT INTO patient_portal_memberships (tenant_id, patient_id, user_id)
SELECT
  '10000000-0000-4000-8000-000000000002',
  p.id,
  '30000000-0000-4000-8000-000000000004'
FROM patients p
JOIN app_users u
  ON u.id = '30000000-0000-4000-8000-000000000004'
 AND u.email = 'joao.paciente@cliniccare.demo'
 AND u.role = 'PATIENT'
WHERE p.tenant_id = '10000000-0000-4000-8000-000000000002'
  AND lower(p.email) = lower(u.email)
ORDER BY CASE WHEN p.id = '50000000-0000-4000-8000-000000000099' THEN 0 ELSE 1 END
LIMIT 1
ON CONFLICT DO NOTHING;

-- Associa o cadastro local a um terapeuta da Clínica Horizonte para que o
-- profissional também consiga localizar o paciente pelos próprios vínculos.
INSERT INTO patient_provider_links (id, tenant_id, patient_id, user_id)
SELECT
  md5('cliniccare-v17-joao-provider-link:' || therapist.id::text)::uuid,
  m.tenant_id,
  m.patient_id,
  therapist.id
FROM patient_portal_memberships m
JOIN app_users therapist ON therapist.tenant_id = m.tenant_id
WHERE m.tenant_id = '10000000-0000-4000-8000-000000000002'
  AND m.user_id = '30000000-0000-4000-8000-000000000004'
  AND therapist.role = 'THERAPIST'
  AND therapist.active = TRUE
ORDER BY therapist.email
LIMIT 1
ON CONFLICT (tenant_id, patient_id, user_id) DO NOTHING;

-- Dois compromissos fictícios na segunda clínica demonstram a separação entre
-- histórico passado e agenda futura ao alternar o seletor do Portal.
WITH selected_patient AS (
  SELECT patient_id
  FROM patient_portal_memberships
  WHERE tenant_id = '10000000-0000-4000-8000-000000000002'
    AND user_id = '30000000-0000-4000-8000-000000000004'
  LIMIT 1
), selected_therapist AS (
  SELECT id, specialty_code
  FROM app_users
  WHERE tenant_id = '10000000-0000-4000-8000-000000000002'
    AND role = 'THERAPIST' AND active = TRUE
  ORDER BY email
  LIMIT 1
), free_past_slot AS (
  SELECT ((d.day::date + TIME '14:00') AT TIME ZONE 'America/Sao_Paulo') AS starts_at
  FROM generate_series(CURRENT_DATE::timestamp - INTERVAL '14 days', CURRENT_DATE::timestamp - INTERVAL '1 day', INTERVAL '1 day') AS d(day)
  CROSS JOIN selected_therapist therapist
  WHERE EXTRACT(ISODOW FROM d.day) BETWEEN 1 AND 5
    AND NOT EXISTS (
      SELECT 1 FROM appointments a
      WHERE a.tenant_id = '10000000-0000-4000-8000-000000000002'
        AND a.therapist_id = therapist.id
        AND a.starts_at < ((d.day::date + TIME '15:00') AT TIME ZONE 'America/Sao_Paulo')
        AND a.ends_at > ((d.day::date + TIME '14:00') AT TIME ZONE 'America/Sao_Paulo')
    )
  ORDER BY d.day DESC
  LIMIT 1
)
INSERT INTO appointments (
  id, tenant_id, patient_id, therapist_id, unit_id, room, specialty_code,
  title, description, starts_at, ends_at, status, price, created_by
)
SELECT
  '60000000-0000-4000-8000-000000000098',
  '10000000-0000-4000-8000-000000000002',
  patient.patient_id, therapist.id,
  '40000000-0000-4000-8000-000000000002',
  'Consultório 01', therapist.specialty_code,
  'Atendimento demonstrativo anterior',
  'Consulta fictícia passada para validar o histórico do portal.',
  slot.starts_at, slot.starts_at + INTERVAL '1 hour', 'COMPLETED', 165.00, therapist.id
FROM selected_patient patient
CROSS JOIN selected_therapist therapist
CROSS JOIN free_past_slot slot
WHERE TRUE
ON CONFLICT (id) DO NOTHING;

WITH selected_patient AS (
  SELECT patient_id
  FROM patient_portal_memberships
  WHERE tenant_id = '10000000-0000-4000-8000-000000000002'
    AND user_id = '30000000-0000-4000-8000-000000000004'
  LIMIT 1
), selected_therapist AS (
  SELECT id, specialty_code
  FROM app_users
  WHERE tenant_id = '10000000-0000-4000-8000-000000000002'
    AND role = 'THERAPIST' AND active = TRUE
  ORDER BY email
  LIMIT 1
), free_future_slot AS (
  SELECT ((d.day::date + TIME '14:00') AT TIME ZONE 'America/Sao_Paulo') AS starts_at
  FROM generate_series(CURRENT_DATE::timestamp + INTERVAL '1 day', CURRENT_DATE::timestamp + INTERVAL '21 days', INTERVAL '1 day') AS d(day)
  CROSS JOIN selected_therapist therapist
  WHERE EXTRACT(ISODOW FROM d.day) BETWEEN 1 AND 5
    AND NOT EXISTS (
      SELECT 1 FROM appointments a
      WHERE a.tenant_id = '10000000-0000-4000-8000-000000000002'
        AND a.therapist_id = therapist.id
        AND a.starts_at < ((d.day::date + TIME '15:00') AT TIME ZONE 'America/Sao_Paulo')
        AND a.ends_at > ((d.day::date + TIME '14:00') AT TIME ZONE 'America/Sao_Paulo')
    )
  ORDER BY d.day
  LIMIT 1
)
INSERT INTO appointments (
  id, tenant_id, patient_id, therapist_id, unit_id, room, specialty_code,
  title, description, starts_at, ends_at, status, price, created_by
)
SELECT
  '60000000-0000-4000-8000-000000000099',
  '10000000-0000-4000-8000-000000000002',
  patient.patient_id, therapist.id,
  '40000000-0000-4000-8000-000000000002',
  'Consultório 01', therapist.specialty_code,
  'Atendimento demonstrativo futuro',
  'Consulta fictícia futura para validar a agenda do portal.',
  slot.starts_at, slot.starts_at + INTERVAL '1 hour', 'SCHEDULED', 165.00, therapist.id
FROM selected_patient patient
CROSS JOIN selected_therapist therapist
CROSS JOIN free_future_slot slot
WHERE TRUE
ON CONFLICT (id) DO NOTHING;

-- Lançamentos demonstrativos separados para a conta de paciente na Clínica Horizonte.
INSERT INTO financial_entries (
  id, tenant_id, entry_type, description, category, amount, due_date, paid_at,
  status, patient_id, cost_center_id, payment_method, notes, created_by
)
SELECT
  CASE WHEN a.status = 'COMPLETED'
       THEN '81000000-0000-4000-8000-000000000099'::uuid
       ELSE '81000000-0000-4000-8000-000000000100'::uuid END,
  a.tenant_id,
  'INCOME',
  CASE WHEN a.status = 'COMPLETED' THEN 'Atendimento anterior · João Pedro' ELSE 'Atendimento futuro · João Pedro' END,
  'Atendimentos', COALESCE(a.price, 165.00),
  (a.starts_at AT TIME ZONE 'America/Sao_Paulo')::date,
  CASE WHEN a.status = 'COMPLETED' THEN (a.starts_at AT TIME ZONE 'America/Sao_Paulo')::date ELSE NULL END,
  CASE WHEN a.status = 'COMPLETED' THEN 'PAID' ELSE 'PENDING' END,
  a.patient_id, cc.id,
  CASE WHEN a.status = 'COMPLETED' THEN 'PIX' ELSE NULL END,
  'Lançamento fictício para demonstrar o financeiro isolado da Clínica Horizonte.',
  a.therapist_id
FROM appointments a
LEFT JOIN cost_centers cc ON cc.tenant_id = a.tenant_id AND cc.code = 'CLIN'
WHERE a.id IN (
  '60000000-0000-4000-8000-000000000098',
  '60000000-0000-4000-8000-000000000099'
)
ON CONFLICT (id) DO NOTHING;

INSERT INTO consents (tenant_id, patient_id, consent_type, version, accepted, accepted_at)
SELECT m.tenant_id, m.patient_id, 'PRIVACY_AND_DATA_PROCESSING', '1.0', TRUE, now()
FROM patient_portal_memberships m
WHERE m.tenant_id = '10000000-0000-4000-8000-000000000002'
  AND m.user_id = '30000000-0000-4000-8000-000000000004'
  AND NOT EXISTS (
    SELECT 1 FROM consents c
    WHERE c.tenant_id = m.tenant_id
      AND c.patient_id = m.patient_id
      AND c.consent_type = 'PRIVACY_AND_DATA_PROCESSING'
      AND c.accepted = TRUE
  );

DO $$ BEGIN
  ALTER TABLE patients FORCE ROW LEVEL SECURITY;
  ALTER TABLE patient_portal_memberships FORCE ROW LEVEL SECURITY;
  ALTER TABLE consents FORCE ROW LEVEL SECURITY;
  ALTER TABLE patient_provider_links FORCE ROW LEVEL SECURITY;
  ALTER TABLE appointments FORCE ROW LEVEL SECURITY;
  ALTER TABLE financial_entries FORCE ROW LEVEL SECURITY;
END $$;
