-- ClinicCare v19: dois espaços autônomos demonstrativos, com carga realista de agenda.
-- Cada profissional atende 7 pacientes por dia útil (segunda a sábado), em slots
-- separados, por 90 dias de demonstração (30 dias anteriores + 60 futuros).
-- As sessões passadas são concluídas; sessões de hoje/futuras permanecem agendadas.

DO $$ DECLARE table_name TEXT; BEGIN
  FOREACH table_name IN ARRAY ARRAY[
    'subscriptions','units','specialties','patients','patient_provider_links',
    'appointments','cost_centers','financial_entries'
  ] LOOP
    EXECUTE format('ALTER TABLE %I NO FORCE ROW LEVEL SECURITY', table_name);
  END LOOP;
END $$;

INSERT INTO tenants (id,name,slug,email,phone,status,operating_mode)
VALUES
 ('11000000-0000-4000-8000-000000000001','Espaço Movimento - Ana Ribeiro','demo-autonomo-ana','ana.ribeiro@autonomo.demo','(11) 98888-1101','ACTIVE','SOLO'),
 ('11000000-0000-4000-8000-000000000002','Consultório Vida Ativa - Marcos Lima','demo-autonomo-marcos','marcos.lima@autonomo.demo','(11) 98888-2202','ACTIVE','SOLO')
ON CONFLICT (id) DO NOTHING;

INSERT INTO subscriptions (id,tenant_id,plan_id,status,started_at,due_date,trial_ends_at,billing_reference)
SELECT '21000000-0000-4000-8000-000000000001','11000000-0000-4000-8000-000000000001',p.id,'TRIAL',CURRENT_DATE,CURRENT_DATE+14,CURRENT_DATE+14,'DEMO-SOLO-ANA'
FROM plans p WHERE p.code='PRO'
ON CONFLICT (id) DO NOTHING;
INSERT INTO subscriptions (id,tenant_id,plan_id,status,started_at,due_date,trial_ends_at,billing_reference)
SELECT '21000000-0000-4000-8000-000000000002','11000000-0000-4000-8000-000000000002',p.id,'TRIAL',CURRENT_DATE,CURRENT_DATE+14,CURRENT_DATE+14,'DEMO-SOLO-MARCOS'
FROM plans p WHERE p.code='PRO'
ON CONFLICT (id) DO NOTHING;

INSERT INTO app_users (
 id,tenant_id,patient_id,full_name,email,password_hash,role,specialty_code,active,must_change_password,
 employment_type,monthly_salary,hourly_rate,work_days,work_start_time,work_end_time
) VALUES
 ('31000000-0000-4000-8000-000000000001','11000000-0000-4000-8000-000000000001',NULL,'Ana Paula Ribeiro - Fisioterapeuta','autonomo.ana@cliniccare.demo',crypt('ClinicCare@2026',gen_salt('bf',12)),'CLINIC_OWNER','FISIO',TRUE,FALSE,'SERVICE_PROVIDER',NULL,NULL,'MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY',TIME '08:00',TIME '18:00'),
 ('31000000-0000-4000-8000-000000000002','11000000-0000-4000-8000-000000000002',NULL,'Marcos Vinícius Lima - Fisioterapeuta','autonomo.marcos@cliniccare.demo',crypt('ClinicCare@2026',gen_salt('bf',12)),'CLINIC_OWNER','FISIO',TRUE,FALSE,'SERVICE_PROVIDER',NULL,NULL,'MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY',TIME '08:00',TIME '18:00')
ON CONFLICT DO NOTHING;

INSERT INTO units (id,tenant_id,name,address,phone,active)
VALUES
 ('41000000-0000-4000-8000-000000000001','11000000-0000-4000-8000-000000000001','Consultório principal','Rua das Acácias, 120 - Jundiaí/SP','(11) 98888-1101',TRUE),
 ('41000000-0000-4000-8000-000000000002','11000000-0000-4000-8000-000000000002','Sala de atendimento','Av. Nove de Julho, 850 - Jundiaí/SP','(11) 98888-2202',TRUE)
ON CONFLICT (id) DO NOTHING;

INSERT INTO specialties (id,tenant_id,code,name,active)
VALUES
 ('42000000-0000-4000-8000-000000000101','11000000-0000-4000-8000-000000000001','FISIO','Fisioterapia',TRUE),
 ('42000000-0000-4000-8000-000000000102','11000000-0000-4000-8000-000000000002','FISIO','Fisioterapia',TRUE)
ON CONFLICT (tenant_id,code) DO NOTHING;

INSERT INTO cost_centers (id,tenant_id,name,code,active)
VALUES
 ('82000000-0000-4000-8000-000000000101','11000000-0000-4000-8000-000000000001','Atendimentos autônomos','ATEND',TRUE),
 ('82000000-0000-4000-8000-000000000102','11000000-0000-4000-8000-000000000002','Atendimentos autônomos','ATEND',TRUE)
ON CONFLICT (id) DO NOTHING;

-- 15 pacientes fictícios por consultório; nenhum paciente precisa de conta de portal.
WITH solo(tenant_id,slug,owner_name) AS (
 VALUES
 ('11000000-0000-4000-8000-000000000001'::uuid,'ana','Ana Paula Ribeiro'),
 ('11000000-0000-4000-8000-000000000002'::uuid,'marcos','Marcos Vinícius Lima')
), first_names(name) AS (
 SELECT unnest(ARRAY['Alice','André','Beatriz','Bruno','Camila','Carlos','Daniela','Eduardo','Fernanda','Gabriel','Helena','Igor','Juliana','Lucas','Mariana'])
), last_names(name) AS (
 SELECT unnest(ARRAY['Almeida','Barbosa','Cardoso','Dias','Esteves','Ferreira','Gomes','Lima','Mendes','Nogueira','Oliveira','Pereira','Queiroz','Ribeiro','Souza'])
)
INSERT INTO patients (
 id,tenant_id,full_name,email,phone,birth_date,gender,address,emergency_contact,notes,status,lgpd_consent,consent_at
)
SELECT
 md5('cliniccare-v19-solo-patient:'||s.slug||':'||n)::uuid,
 s.tenant_id,
 fn.name||' '||ln.name||' - Paciente demonstração '||lpad(n::text,2,'0'),
 'paciente.'||s.slug||'.'||lpad(n::text,2,'0')||'@cliniccare.demo',
 '(11) 97777-'||lpad((CASE WHEN s.slug='ana' THEN 1100 ELSE 2200 END+n)::text,4,'0'),
 DATE '1975-01-01'+(n*420),
 CASE WHEN n%2=0 THEN 'Feminino' ELSE 'Masculino' END,
 jsonb_build_object('cidade','Jundiaí','estado','SP','bairro','Centro'),
 jsonb_build_object('nome','Contato fictício','telefone','(11) 97777-0000'),
 'Paciente fictício vinculado ao consultório autônomo para demonstração da agenda.',
 'ACTIVE',TRUE,now()
FROM solo s
CROSS JOIN generate_series(1,15) AS seq(n)
JOIN LATERAL (SELECT name FROM first_names ORDER BY name LIMIT 1 OFFSET ((seq.n-1)%15)) fn ON TRUE
JOIN LATERAL (SELECT name FROM last_names ORDER BY name LIMIT 1 OFFSET ((seq.n+4)%15)) ln ON TRUE
ON CONFLICT (id) DO NOTHING;

-- Relaciona todos os pacientes do consultório ao respectivo proprietário/profissional.
INSERT INTO patient_provider_links (id,tenant_id,patient_id,user_id)
SELECT
 md5('cliniccare-v19-solo-provider-link:'||p.id::text)::uuid,
 p.tenant_id,p.id,u.id
FROM patients p
JOIN app_users u ON u.tenant_id=p.tenant_id AND u.role='CLINIC_OWNER'
WHERE p.tenant_id IN ('11000000-0000-4000-8000-000000000001','11000000-0000-4000-8000-000000000002')
ON CONFLICT (tenant_id,patient_id,user_id) DO NOTHING;

-- Sete atendimentos diários por profissional, em dias de trabalho (segunda a sábado).
-- Há histórico e agenda futura. Domingo não recebe sessões porque não está na jornada.
WITH solo(tenant_id,owner_id,unit_id,specialty_code,slug,price) AS (
 SELECT t.id,u.id,un.id,u.specialty_code,
        CASE WHEN t.id='11000000-0000-4000-8000-000000000001'::uuid THEN 'ana' ELSE 'marcos' END,
        CASE WHEN t.id='11000000-0000-4000-8000-000000000001'::uuid THEN 180.00 ELSE 195.00 END
 FROM tenants t
 JOIN app_users u ON u.tenant_id=t.id AND u.role='CLINIC_OWNER'
 JOIN units un ON un.tenant_id=t.id
 WHERE t.id IN ('11000000-0000-4000-8000-000000000001','11000000-0000-4000-8000-000000000002')
), slots(slot_no,start_time) AS (
 VALUES (1,TIME '08:00'),(2,TIME '09:00'),(3,TIME '10:00'),(4,TIME '11:00'),
        (5,TIME '14:00'),(6,TIME '15:00'),(7,TIME '16:00')
)
INSERT INTO appointments (
 id,tenant_id,patient_id,therapist_id,unit_id,room,specialty_code,title,description,
 starts_at,ends_at,status,price,created_by
)
SELECT
 md5('cliniccare-v19-solo-appointment:'||s.tenant_id::text||':'||calendar.day::date::text||':'||slots.slot_no::text)::uuid,
 s.tenant_id,p.id,s.owner_id,s.unit_id,'Consultório principal',s.specialty_code,
 'Sessão de fisioterapia',
 'Atendimento fictício gerado pela massa de demonstração do modo autônomo.',
 ((calendar.day::date+slots.start_time) AT TIME ZONE 'America/Sao_Paulo'),
 ((calendar.day::date+slots.start_time) AT TIME ZONE 'America/Sao_Paulo')+INTERVAL '1 hour',
 CASE WHEN calendar.day::date<CURRENT_DATE THEN 'COMPLETED' ELSE 'SCHEDULED' END,
 s.price,s.owner_id
FROM solo s
CROSS JOIN generate_series((CURRENT_DATE-INTERVAL '30 days')::date::timestamp,(CURRENT_DATE+INTERVAL '60 days')::date::timestamp,INTERVAL '1 day') AS calendar(day)
CROSS JOIN slots
JOIN LATERAL (
 SELECT patient.id
 FROM patients patient
 WHERE patient.tenant_id=s.tenant_id
 ORDER BY patient.id
 LIMIT 1 OFFSET ((EXTRACT(DOY FROM calendar.day)::integer+slots.slot_no-1)%15)
) p ON TRUE
WHERE EXTRACT(ISODOW FROM calendar.day) BETWEEN 1 AND 6
ON CONFLICT (id) DO NOTHING;

-- Uma receita por sessão passada concluída, para popular o financeiro de cada solo.
INSERT INTO financial_entries (
 id,tenant_id,entry_type,description,category,amount,due_date,paid_at,status,
 patient_id,cost_center_id,payment_method,notes,created_by
)
SELECT
 md5('cliniccare-v19-solo-income:'||a.id::text)::uuid,
 a.tenant_id,'INCOME','Atendimento concluído - demonstração','Atendimentos',a.price,
 (a.starts_at AT TIME ZONE 'America/Sao_Paulo')::date,
 (a.starts_at AT TIME ZONE 'America/Sao_Paulo')::date,'PAID',a.patient_id,cc.id,'PIX',
 'Receita fictícia associada a um atendimento passado do consultório autônomo.',a.therapist_id
FROM appointments a
JOIN cost_centers cc ON cc.tenant_id=a.tenant_id AND cc.code='ATEND'
WHERE a.tenant_id IN ('11000000-0000-4000-8000-000000000001','11000000-0000-4000-8000-000000000002')
  AND a.status='COMPLETED'
ON CONFLICT (id) DO NOTHING;

DO $$ DECLARE table_name TEXT; BEGIN
  FOREACH table_name IN ARRAY ARRAY[
    'subscriptions','units','specialties','patients','patient_provider_links',
    'appointments','cost_centers','financial_entries'
  ] LOOP
    EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY', table_name);
  END LOOP;
END $$;
