-- Dados fictícios para desenvolvimento e demonstração. Senha comum: ClinicCare@2026
-- As migrações são executadas pelo usuário proprietário das tabelas; retiramos FORCE
-- temporariamente para permitir a carga inicial e o restauramos ao final.
DO $$ DECLARE t TEXT; BEGIN
  FOREACH t IN ARRAY ARRAY['subscriptions','units','sectors','specialties','patients','patient_provider_links','appointments','clinical_records','clinical_attachments','cost_centers','financial_entries','notifications','catalog_records','audit_events','consents'] LOOP
    EXECUTE format('ALTER TABLE %I NO FORCE ROW LEVEL SECURITY', t);
  END LOOP;
END $$;

INSERT INTO tenants (id,name,slug,document_number,email,phone,status)
VALUES ('10000000-0000-4000-8000-000000000001','Clínica Modelo ClinicCare','clinica-modelo','12.345.678/0001-90','contato@clinicamodelo.com.br','(11) 4000-1234','ACTIVE')
ON CONFLICT (id) DO NOTHING;

INSERT INTO subscriptions (id,tenant_id,plan_id,status,started_at,due_date,trial_ends_at,billing_reference)
SELECT '20000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000001',id,'TRIAL',CURRENT_DATE,CURRENT_DATE+14,CURRENT_DATE+14,'DEMO-CLINICCARE'
FROM plans WHERE code='PRO' ON CONFLICT (id) DO NOTHING;

INSERT INTO app_users (id,tenant_id,patient_id,full_name,email,password_hash,role,specialty_code,active,must_change_password)
VALUES
('30000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000001',NULL,'Mariana Oliveira - Proprietária','proprietaria@cliniccare.demo',crypt('ClinicCare@2026',gen_salt('bf',12)),'CLINIC_OWNER',NULL,TRUE,FALSE),
('30000000-0000-4000-8000-000000000002','10000000-0000-4000-8000-000000000001',NULL,'Rafael Costa - Fisioterapeuta','terapeuta@cliniccare.demo',crypt('ClinicCare@2026',gen_salt('bf',12)),'THERAPIST','FISIO',TRUE,FALSE),
('30000000-0000-4000-8000-000000000003','10000000-0000-4000-8000-000000000001',NULL,'Camila Santos - Recepção','recepcao@cliniccare.demo',crypt('ClinicCare@2026',gen_salt('bf',12)),'RECEPTIONIST',NULL,TRUE,FALSE)
ON CONFLICT (id) DO NOTHING;

INSERT INTO units (id,tenant_id,name,address,phone,active)
VALUES ('40000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000001','Unidade Centro','Rua das Flores, 120 - Centro, Jundiaí/SP','(11) 4000-1234',TRUE)
ON CONFLICT (id) DO NOTHING;
INSERT INTO sectors (id,tenant_id,name,description,active)
VALUES ('41000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000001','Reabilitação','Atendimentos de fisioterapia e terapia ocupacional',TRUE)
ON CONFLICT (id) DO NOTHING;
INSERT INTO specialties (id,tenant_id,code,name,active) VALUES
('42000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000001','FISIO','Fisioterapia',TRUE),
('42000000-0000-4000-8000-000000000002','10000000-0000-4000-8000-000000000001','TO','Terapia Ocupacional',TRUE),
('42000000-0000-4000-8000-000000000003','10000000-0000-4000-8000-000000000001','PSICO','Psicologia',TRUE)
ON CONFLICT (id) DO NOTHING;

INSERT INTO patients (id,tenant_id,full_name,social_name,email,phone,birth_date,document_number,gender,address,emergency_contact,notes,status,lgpd_consent,consent_at)
VALUES
('50000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000001','João Pedro Almeida',NULL,'joao.paciente@cliniccare.demo','(11) 99999-1001','1992-04-18','123.456.789-00','Masculino','{"cidade":"Jundiaí","estado":"SP","bairro":"Centro"}'::jsonb,'{"nome":"Ana Almeida","telefone":"(11) 99999-1002"}'::jsonb,'Paciente fictício para testes de agenda e prontuário.','ACTIVE',TRUE,now()),
('50000000-0000-4000-8000-000000000002','10000000-0000-4000-8000-000000000001','Beatriz Ferreira',NULL,'beatriz.paciente@cliniccare.demo','(11) 99999-2001','1987-09-03','987.654.321-00','Feminino','{"cidade":"Jundiaí","estado":"SP","bairro":"Vila Arens"}'::jsonb,'{"nome":"Carlos Ferreira","telefone":"(11) 99999-2002"}'::jsonb,'Paciente fictícia para testes.','ACTIVE',TRUE,now())
ON CONFLICT (id) DO NOTHING;

INSERT INTO app_users (id,tenant_id,patient_id,full_name,email,password_hash,role,active,must_change_password)
VALUES ('30000000-0000-4000-8000-000000000004','10000000-0000-4000-8000-000000000001','50000000-0000-4000-8000-000000000001','João Pedro Almeida - Portal','joao.paciente@cliniccare.demo',crypt('ClinicCare@2026',gen_salt('bf',12)),'PATIENT',TRUE,FALSE)
ON CONFLICT (id) DO NOTHING;

INSERT INTO patient_provider_links (id,tenant_id,patient_id,user_id) VALUES
('43000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000001','50000000-0000-4000-8000-000000000001','30000000-0000-4000-8000-000000000002'),
('43000000-0000-4000-8000-000000000002','10000000-0000-4000-8000-000000000001','50000000-0000-4000-8000-000000000002','30000000-0000-4000-8000-000000000002')
ON CONFLICT (id) DO NOTHING;

INSERT INTO appointments (id,tenant_id,patient_id,therapist_id,unit_id,room,specialty_code,title,description,starts_at,ends_at,status,price,created_by)
VALUES
('60000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000001','50000000-0000-4000-8000-000000000001','30000000-0000-4000-8000-000000000002','40000000-0000-4000-8000-000000000001','Sala 01','FISIO','Avaliação fisioterapêutica','Avaliação inicial - dado fictício',date_trunc('day',now())+interval '1 day 09 hours',date_trunc('day',now())+interval '1 day 10 hours','SCHEDULED',180.00,'30000000-0000-4000-8000-000000000001'),
('60000000-0000-4000-8000-000000000002','10000000-0000-4000-8000-000000000001','50000000-0000-4000-8000-000000000002','30000000-0000-4000-8000-000000000002','40000000-0000-4000-8000-000000000001','Sala 02','FISIO','Sessão de fisioterapia','Sessão de acompanhamento - dado fictício',date_trunc('day',now())+interval '1 day 10 hours',date_trunc('day',now())+interval '1 day 11 hours','CONFIRMED',150.00,'30000000-0000-4000-8000-000000000001')
ON CONFLICT (id) DO NOTHING;

INSERT INTO clinical_records (id,tenant_id,patient_id,appointment_id,author_id,specialty_code,template_code,title,content,record_type,status)
VALUES ('70000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000001','50000000-0000-4000-8000-000000000001','60000000-0000-4000-8000-000000000001','30000000-0000-4000-8000-000000000002','FISIO','EVOLUCAO_FISIO','Avaliação inicial - exemplo','{"queixaPrincipal":"Dor lombar (dado fictício)","objetivos":"Melhora da mobilidade","conduta":"Avaliação funcional inicial"}'::jsonb,'EVOLUTION','SIGNED')
ON CONFLICT (id) DO NOTHING;

INSERT INTO cost_centers (id,tenant_id,name,code,active)
VALUES ('80000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000001','Atendimentos clínicos','CLIN',TRUE)
ON CONFLICT (id) DO NOTHING;
INSERT INTO financial_entries (id,tenant_id,entry_type,description,category,amount,due_date,paid_at,status,patient_id,cost_center_id,payment_method,notes,created_by)
VALUES
('81000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000001','RECEIVABLE','Sessão - João Pedro','Atendimento',180.00,CURRENT_DATE+1,NULL,'PENDING','50000000-0000-4000-8000-000000000001','80000000-0000-4000-8000-000000000001',NULL,'Lançamento fictício para demonstração.','30000000-0000-4000-8000-000000000001'),
('81000000-0000-4000-8000-000000000002','10000000-0000-4000-8000-000000000001','PAYABLE','Materiais de atendimento','Material',320.00,CURRENT_DATE+5,NULL,'PENDING',NULL,'80000000-0000-4000-8000-000000000001',NULL,'Despesa fictícia para demonstração.','30000000-0000-4000-8000-000000000001')
ON CONFLICT (id) DO NOTHING;

DO $$ DECLARE t TEXT; BEGIN
  FOREACH t IN ARRAY ARRAY['subscriptions','units','sectors','specialties','patients','patient_provider_links','appointments','clinical_records','clinical_attachments','cost_centers','financial_entries','notifications','catalog_records','audit_events','consents'] LOOP
    EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY', t);
  END LOOP;
END $$;
