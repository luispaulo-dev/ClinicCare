-- Massa de demonstração ClinicCare v14: duas clínicas, dois proprietários,
-- pelo menos dois colaboradores por categoria e 15 pacientes por terapeuta.
-- Todas as informações são fictícias. Senha de demonstração: ClinicCare@2026
DO $$ DECLARE t TEXT; BEGIN
  FOREACH t IN ARRAY ARRAY['subscriptions','units','sectors','specialties','patients','patient_provider_links','appointments','clinical_records','clinical_attachments','cost_centers','financial_entries','notifications','catalog_records','audit_events','consents'] LOOP
    EXECUTE format('ALTER TABLE %I NO FORCE ROW LEVEL SECURITY', t);
  END LOOP;
END $$;

INSERT INTO tenants (id,name,slug,document_number,email,phone,status) VALUES
('10000000-0000-4000-8000-000000000002','Clínica Horizonte ClinicCare','clinica-horizonte','98.765.432/0001-10','contato@clinicahorizonte.demo','(11) 4000-2233','ACTIVE')
ON CONFLICT (id) DO NOTHING;

INSERT INTO subscriptions (id,tenant_id,plan_id,status,started_at,due_date,trial_ends_at,billing_reference)
SELECT '20000000-0000-4000-8000-000000000002','10000000-0000-4000-8000-000000000002',id,'TRIAL',CURRENT_DATE,CURRENT_DATE+14,CURRENT_DATE+14,'DEMO-HORIZONTE'
FROM plans WHERE code='PRO' ON CONFLICT (id) DO NOTHING;

INSERT INTO app_users (id,tenant_id,patient_id,full_name,email,password_hash,role,specialty_code,active,must_change_password,employment_type,monthly_salary,hourly_rate,work_days,work_start_time,work_end_time)
VALUES
('30000000-0000-4000-8000-000000000102','10000000-0000-4000-8000-000000000002',NULL,'André Martins - Proprietário','andre.proprietario@cliniccare.demo',crypt('ClinicCare@2026',gen_salt('bf',12)),'CLINIC_OWNER',NULL,TRUE,FALSE,'CLT',NULL,NULL,NULL,NULL,NULL)
ON CONFLICT (id) DO NOTHING;

INSERT INTO units (id,tenant_id,name,address,phone,active) VALUES
('40000000-0000-4000-8000-000000000002','10000000-0000-4000-8000-000000000002','Unidade Jardim','Av. Nove de Julho, 900 - Jundiaí/SP','(11) 4000-2233',TRUE)
ON CONFLICT (id) DO NOTHING;
INSERT INTO sectors (id,tenant_id,name,description,active) VALUES
('41000000-0000-4000-8000-000000000002','10000000-0000-4000-8000-000000000002','Atendimento Multidisciplinar','Fisioterapia, terapia ocupacional e psicologia',TRUE)
ON CONFLICT (id) DO NOTHING;
INSERT INTO specialties (id,tenant_id,code,name,active) VALUES
('42000000-0000-4000-8000-000000000011','10000000-0000-4000-8000-000000000002','FISIO','Fisioterapia',TRUE),
('42000000-0000-4000-8000-000000000012','10000000-0000-4000-8000-000000000002','TO','Terapia Ocupacional',TRUE),
('42000000-0000-4000-8000-000000000013','10000000-0000-4000-8000-000000000002','PSICO','Psicologia',TRUE)
ON CONFLICT (id) DO NOTHING;

DO $$
DECLARE
  tenant_ids UUID[] := ARRAY['10000000-0000-4000-8000-000000000001'::uuid,'10000000-0000-4000-8000-000000000002'::uuid];
  tenant_idx INT; role_idx INT; employee_idx INT; patient_idx INT;
  tenant_uuid UUID; employee_uuid UUID; patient_uuid UUID;
  role_codes TEXT[] := ARRAY['THERAPIST','COORDINATOR','RECEPTIONIST','STAFF','CLINIC_ADMIN'];
  role_names TEXT[] := ARRAY['Terapeuta','Coordenação','Recepção','Apoio','Administrador'];
  specialty_codes TEXT[] := ARRAY['FISIO','TO','PSICO'];
  first_names TEXT[] := ARRAY['Ana','Bruno','Carla','Daniel','Elisa','Felipe','Gabriela','Henrique','Isabela','João','Karen','Lucas','Marina','Nicolas','Olívia'];
  last_names TEXT[] := ARRAY['Almeida','Barbosa','Cardoso','Dias','Esteves','Freitas','Gomes','Lima','Mendes','Nogueira','Oliveira','Pereira','Queiroz','Ribeiro','Souza'];
  employee_name TEXT; employee_email TEXT; employment TEXT; specialty TEXT;
  start_employee INT;
BEGIN
  FOR tenant_idx IN 1..2 LOOP
    tenant_uuid := tenant_ids[tenant_idx];
    -- A primeira clínica já tem um terapeuta e uma pessoa na recepção no seed V4.
    FOR role_idx IN 1..array_length(role_codes,1) LOOP
      start_employee := 1;
      IF tenant_idx=1 AND role_idx IN (1,3) THEN start_employee := 2; END IF;
      FOR employee_idx IN start_employee..2 LOOP
        employee_uuid := md5('cliniccare-v14-user:'||tenant_idx||':'||role_idx||':'||employee_idx)::uuid;
        employee_name := role_names[role_idx]||' '||employee_idx||' - Clínica '||tenant_idx;
        employee_email := lower(role_codes[role_idx])||employee_idx||'.clinica'||tenant_idx||'@cliniccare.demo';
        employment := CASE WHEN employee_idx=1 THEN 'CLT' ELSE 'SERVICE_PROVIDER' END;
        specialty := CASE WHEN role_idx=1 THEN specialty_codes[((employee_idx-1)%3)+1] ELSE NULL END;
        INSERT INTO app_users (id,tenant_id,patient_id,full_name,email,password_hash,role,specialty_code,active,must_change_password,employment_type,monthly_salary,hourly_rate,payroll_absence_policy,clt_absence_count,clt_absence_month,work_days,work_start_time,work_end_time)
        VALUES (employee_uuid,tenant_uuid,NULL,employee_name,employee_email,crypt('ClinicCare@2026',gen_salt('bf',12)),role_codes[role_idx],specialty,TRUE,FALSE,employment,
          CASE WHEN employment='CLT' THEN 3400.00+role_idx*100 ELSE NULL END,
          CASE WHEN employment='SERVICE_PROVIDER' THEN 75.00+role_idx*5 ELSE NULL END,
          'INTEGRAL',0,NULL,
          CASE WHEN employment='CLT' THEN 'MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY' ELSE NULL END,
          CASE WHEN employment='CLT' THEN TIME '08:00' ELSE NULL END,
          CASE WHEN employment='CLT' THEN TIME '17:00' ELSE NULL END)
        ON CONFLICT (id) DO NOTHING;

        IF role_idx=1 THEN
          FOR patient_idx IN 1..15 LOOP
            patient_uuid := md5('cliniccare-v14-patient:'||tenant_idx||':'||employee_uuid::text||':'||patient_idx)::uuid;
            INSERT INTO patients (id,tenant_id,full_name,email,phone,birth_date,gender,address,emergency_contact,notes,status,lgpd_consent,consent_at)
            VALUES (patient_uuid,tenant_uuid,
              first_names[patient_idx]||' '||last_names[((patient_idx+employee_idx-2)%array_length(last_names,1))+1]||' · Paciente '||patient_idx,
              'paciente.'||tenant_idx||'.'||role_idx||'.'||employee_idx||'.'||patient_idx||'@cliniccare.demo',
              '(11) 98888-'||lpad((tenant_idx*1000+employee_idx*100+patient_idx)::text,4,'0'),
              DATE '1980-01-01'+(patient_idx*530),
              CASE WHEN patient_idx%2=0 THEN 'Feminino' ELSE 'Masculino' END,
              jsonb_build_object('cidade','Jundiaí','estado','SP','bairro','Centro'),
              jsonb_build_object('nome','Contato de emergência','telefone','(11) 97777-0000'),
              'Paciente fictício criado para demonstração e testes do ClinicCare v14.',
              'ACTIVE',TRUE,now())
            ON CONFLICT (id) DO NOTHING;
            INSERT INTO patient_provider_links (id,tenant_id,patient_id,user_id)
            VALUES (md5('cliniccare-v14-link:'||tenant_idx||':'||employee_uuid::text||':'||patient_idx)::uuid,tenant_uuid,patient_uuid,employee_uuid)
            ON CONFLICT (tenant_id,patient_id,user_id) DO NOTHING;
          END LOOP;
        END IF;
      END LOOP;
    END LOOP;
  END LOOP;

  -- Completa a base do terapeuta que já existia no seed original para garantir 15 pacientes vinculados.
  FOR patient_idx IN 3..15 LOOP
    patient_uuid := md5('cliniccare-v14-existing-therapist:'||patient_idx)::uuid;
    INSERT INTO patients (id,tenant_id,full_name,email,phone,birth_date,gender,address,emergency_contact,notes,status,lgpd_consent,consent_at)
    VALUES (patient_uuid,'10000000-0000-4000-8000-000000000001',
      first_names[patient_idx]||' '||last_names[patient_idx]||' · Paciente adicional',
      'paciente.extra.'||patient_idx||'@cliniccare.demo','(11) 96666-'||lpad((1000+patient_idx)::text,4,'0'),
      DATE '1978-01-01'+(patient_idx*400),CASE WHEN patient_idx%2=0 THEN 'Feminino' ELSE 'Masculino' END,
      jsonb_build_object('cidade','Jundiaí','estado','SP','bairro','Vila Arens'),
      jsonb_build_object('nome','Contato de emergência','telefone','(11) 97777-0000'),
      'Paciente fictício para demonstração.', 'ACTIVE',TRUE,now()) ON CONFLICT (id) DO NOTHING;
    INSERT INTO patient_provider_links (id,tenant_id,patient_id,user_id)
    VALUES (md5('cliniccare-v14-existing-link:'||patient_idx)::uuid,'10000000-0000-4000-8000-000000000001',patient_uuid,'30000000-0000-4000-8000-000000000002')
    ON CONFLICT (tenant_id,patient_id,user_id) DO NOTHING;
  END LOOP;
END $$;

DO $$ DECLARE t TEXT; BEGIN
  FOREACH t IN ARRAY ARRAY['subscriptions','units','sectors','specialties','patients','patient_provider_links','appointments','clinical_records','clinical_attachments','cost_centers','financial_entries','notifications','catalog_records','audit_events','consents'] LOOP
    EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY', t);
  END LOOP;
END $$;
