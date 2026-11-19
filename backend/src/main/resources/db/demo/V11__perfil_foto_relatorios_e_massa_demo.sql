-- ClinicCare v15: foto de perfil, remuneração PJ mensal e massa de demonstração completa.
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS profile_photo_path TEXT;
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS profile_photo_content_type VARCHAR(80);

-- Funções administrativas PJ não dependem de sessões; sua remuneração é mensal.
UPDATE app_users
SET monthly_salary = CASE role
    WHEN 'COORDINATOR' THEN 5200.00
    WHEN 'CLINIC_ADMIN' THEN 4800.00
    WHEN 'RECEPTIONIST' THEN 3000.00
    WHEN 'STAFF' THEN 2700.00
    ELSE monthly_salary END,
    hourly_rate = NULL
WHERE employment_type='SERVICE_PROVIDER' AND role IN ('COORDINATOR','CLINIC_ADMIN','RECEPTIONIST','STAFF')
  AND tenant_id IN ('10000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000002');

DO $$ DECLARE t TEXT; BEGIN
  FOREACH t IN ARRAY ARRAY['units','sectors','specialties','patients','patient_provider_links','appointments','clinical_records','clinical_attachments','cost_centers','financial_entries','catalog_records','consents'] LOOP
    EXECUTE format('ALTER TABLE %I NO FORCE ROW LEVEL SECURITY', t);
  END LOOP;
END $$;

-- Centros de custo para cada clínica de demonstração.
INSERT INTO cost_centers(id,tenant_id,name,code,active)
SELECT md5('cliniccare-v15-cost-center:'||t.id::text||':'||v.code)::uuid,t.id,v.name,v.code,TRUE
FROM tenants t CROSS JOIN (VALUES ('CLIN','Atendimentos clínicos'),('ADMIN','Administração'),('PEOP','Pessoal e equipe'),('INFRA','Infraestrutura')) v(code,name)
WHERE t.id IN ('10000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000002')
ON CONFLICT(id) DO NOTHING;

-- Cadastros de apoio: salas, templates, questionários, escalas, disponibilidade, bloqueios e comunicações.
WITH samples(category,name,payload) AS (VALUES
 ('rooms','Consultório 01','{"description":"Sala individual equipada para atendimentos clínicos.","capacity":1,"resources":["maca","mesa","cadeiras"]}'::jsonb),
 ('rooms','Consultório 02','{"description":"Sala para avaliações e atendimentos individuais.","capacity":1,"resources":["maca","mesa"]}'::jsonb),
 ('rooms','Sala de atividades em grupo','{"description":"Ambiente amplo para atividades terapêuticas em grupo.","capacity":8,"resources":["colchonetes","materiais lúdicos"]}'::jsonb),
 ('clinical-templates','Evolução clínica padrão','{"description":"Modelo base para evolução clínica.","fields":[{"name":"objetivo","label":"Objetivo da sessão","type":"textarea","required":true},{"name":"procedimentos","label":"Procedimentos realizados","type":"textarea"},{"name":"resposta","label":"Resposta do paciente","type":"textarea"},{"name":"conduta","label":"Conduta e plano","type":"textarea"}]}'::jsonb),
 ('clinical-templates','Avaliação inicial','{"description":"Modelo para avaliação e planejamento inicial.","fields":[{"name":"queixa","label":"Queixa principal","type":"textarea","required":true},{"name":"historico","label":"Histórico clínico","type":"textarea"},{"name":"avaliacao","label":"Achados da avaliação","type":"textarea"},{"name":"objetivos","label":"Objetivos terapêuticos","type":"textarea"}]}'::jsonb),
 ('questionnaires','Questionário de satisfação','{"description":"Instrumento fictício de demonstração, não validado clinicamente.","items":["Como avalia o atendimento?","As orientações foram compreendidas?","Há alguma observação adicional?"],"scoring":"Não pontuado automaticamente"}'::jsonb),
 ('questionnaires','Triagem inicial multidisciplinar','{"description":"Roteiro de triagem demonstrativo.","items":["Motivo da procura","Histórico relevante","Necessidades e prioridades","Encaminhamentos necessários"],"scoring":"Qualitativo"}'::jsonb),
 ('scales','Escala funcional demonstrativa','{"description":"Referência interna de demonstração; não substitui instrumento validado.","min":0,"max":10,"interpretation":"Registrar observação clínica junto ao resultado."}'::jsonb),
 ('availability','Horário padrão da equipe','{"description":"Disponibilidade de referência para demonstração.","days":["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY"],"start":"08:00","end":"18:00"}'::jsonb),
 ('schedule-blocks','Reunião clínica semanal','{"description":"Bloqueio demonstrativo para reunião da equipe.","weekday":"WEDNESDAY","start":"12:00","end":"13:00"}'::jsonb),
 ('communications','Confirmação de agendamento','{"description":"Modelo de mensagem para uso futuro.","channel":"IN_APP","body":"Olá, {nome}. Seu atendimento está previsto para {data} às {hora}. Entre em contato com a clínica caso precise ajustar o horário."}'::jsonb),
 ('communications','Lembrete de atendimento','{"description":"Modelo de lembrete para uso futuro.","channel":"IN_APP","body":"Olá, {nome}. Lembramos do seu atendimento em {data} às {hora}."}'::jsonb),
 ('specialties','Fisioterapia','{"description":"Especialidade demonstrativa.","code":"FISIO"}'::jsonb),
 ('specialties','Terapia Ocupacional','{"description":"Especialidade demonstrativa.","code":"TO"}'::jsonb),
 ('specialties','Psicologia','{"description":"Especialidade demonstrativa.","code":"PSICO"}'::jsonb),
 ('sectors','Atendimento clínico','{"description":"Setor de atendimentos e acompanhamento dos pacientes."}'::jsonb),
 ('sectors','Recepção e acolhimento','{"description":"Setor de atendimento inicial e organização da agenda."}'::jsonb)
)
INSERT INTO catalog_records(id,tenant_id,category,name,payload,active)
SELECT md5('cliniccare-v15-catalog:'||t.id::text||':'||s.category||':'||s.name)::uuid,t.id,s.category,s.name,s.payload,TRUE
FROM tenants t CROSS JOIN samples s
WHERE t.id IN ('10000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000002')
  AND NOT EXISTS(SELECT 1 FROM catalog_records c WHERE c.tenant_id=t.id AND c.category=s.category AND c.name=s.name)
ON CONFLICT(id) DO NOTHING;

-- Atendimentos nos períodos passado, mês atual e futuro, vinculados aos pacientes de cada terapeuta.
DO $$
DECLARE link_row RECORD; visit_idx INT; ap_id UUID; ap_start TIMESTAMPTZ; ap_end TIMESTAMPTZ; ap_status TEXT; ap_price NUMERIC(12,2); unit_uuid UUID;
BEGIN
 FOR link_row IN
   SELECT l.tenant_id,l.patient_id,l.user_id,u.specialty_code,
          row_number() OVER(PARTITION BY l.tenant_id,l.user_id ORDER BY l.patient_id) AS seq
   FROM patient_provider_links l JOIN app_users u ON u.id=l.user_id
   WHERE l.tenant_id IN ('10000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000002')
     AND u.role='THERAPIST' AND u.active=TRUE
 LOOP
   SELECT id INTO unit_uuid FROM units WHERE tenant_id=link_row.tenant_id ORDER BY created_at LIMIT 1;
   FOR visit_idx IN 1..3 LOOP
     ap_id:=md5('cliniccare-v15-appointment:'||link_row.tenant_id::text||':'||link_row.user_id::text||':'||link_row.patient_id::text||':'||visit_idx)::uuid;
     ap_start:=CASE visit_idx
       WHEN 1 THEN (CURRENT_DATE - (35 + (link_row.seq::int % 25)))::timestamp + interval '9 hours' + ((link_row.seq::int % 5) * interval '1 hour')
       WHEN 2 THEN (CURRENT_DATE - (link_row.seq::int % 12))::timestamp + interval '9 hours' + ((link_row.seq::int % 5) * interval '1 hour')
       ELSE (CURRENT_DATE + 2 + (link_row.seq::int % 18))::timestamp + interval '9 hours' + ((link_row.seq::int % 5) * interval '1 hour') END AT TIME ZONE 'America/Sao_Paulo';
     ap_end:=ap_start+interval '1 hour';
     ap_status:=CASE WHEN visit_idx=1 THEN 'COMPLETED' WHEN visit_idx=2 AND link_row.seq::int%7=0 THEN 'NO_SHOW_NOTICE' WHEN visit_idx=2 AND link_row.seq::int%9=0 THEN 'NO_SHOW' WHEN visit_idx=2 THEN 'COMPLETED' ELSE 'SCHEDULED' END;
     ap_price:=CASE WHEN link_row.specialty_code='PSICO' THEN 190.00 WHEN link_row.specialty_code='TO' THEN 175.00 ELSE 165.00 END;
     INSERT INTO appointments(id,tenant_id,patient_id,therapist_id,unit_id,room,specialty_code,title,description,starts_at,ends_at,status,price,created_by)
     VALUES(ap_id,link_row.tenant_id,link_row.patient_id,link_row.user_id,unit_uuid,
       CASE WHEN link_row.seq::int%3=0 THEN 'Sala de atividades em grupo' WHEN link_row.seq::int%2=0 THEN 'Consultório 02' ELSE 'Consultório 01' END,
       link_row.specialty_code,'Atendimento de demonstração', 'Registro fictício para testar agenda, histórico e relatórios.',ap_start,ap_end,ap_status,ap_price,link_row.user_id)
     ON CONFLICT(id) DO NOTHING;
     IF ap_status='COMPLETED' THEN
       INSERT INTO clinical_records(id,tenant_id,patient_id,appointment_id,author_id,specialty_code,title,content,record_type,status)
       VALUES(md5('cliniccare-v15-record:'||ap_id::text)::uuid,link_row.tenant_id,link_row.patient_id,ap_id,link_row.user_id,link_row.specialty_code,
         'Evolução · Atendimento de demonstração',jsonb_build_object('texto','Atendimento fictício concluído para demonstração do prontuário. Não representa informação clínica real.','procedimentos','Registro demonstrativo.','conduta','Manter acompanhamento conforme planejamento.'),'EVOLUTION','DRAFT')
       ON CONFLICT(id) DO NOTHING;
     END IF;
   END LOOP;
 END LOOP;
END $$;

-- Receitas lançadas a partir dos atendimentos de demonstração.
INSERT INTO financial_entries(id,tenant_id,entry_type,description,category,amount,due_date,paid_at,status,patient_id,cost_center_id,payment_method,notes,created_by)
SELECT md5('cliniccare-v15-income:'||a.id::text)::uuid,a.tenant_id,'INCOME','Atendimento · '||p.full_name,'Atendimentos',COALESCE(a.price,165.00),
       (a.starts_at AT TIME ZONE 'America/Sao_Paulo')::date,
       CASE WHEN a.status='COMPLETED' THEN (a.starts_at AT TIME ZONE 'America/Sao_Paulo')::date ELSE NULL END,
       CASE WHEN a.status='COMPLETED' THEN 'PAID' ELSE 'PENDING' END,a.patient_id,cc.id,
       CASE WHEN a.status='COMPLETED' THEN 'PIX' ELSE NULL END,'Lançamento fictício gerado pela migration de demonstração.',a.therapist_id
FROM appointments a JOIN patients p ON p.id=a.patient_id
LEFT JOIN cost_centers cc ON cc.tenant_id=a.tenant_id AND cc.code='CLIN'
WHERE a.tenant_id IN ('10000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000002')
  AND a.title='Atendimento de demonstração'
  AND a.status IN ('COMPLETED','SCHEDULED')
ON CONFLICT(id) DO NOTHING;

-- Despesas e remunerações para testar os filtros financeiros por colaborador e regime.
INSERT INTO financial_entries(id,tenant_id,entry_type,description,category,amount,due_date,paid_at,status,employee_id,cost_center_id,payment_method,notes,created_by)
SELECT md5('cliniccare-v15-payroll-expense:'||u.id::text)::uuid,u.tenant_id,'EXPENSE','Remuneração · '||u.full_name,'Folha e prestadores',
       CASE WHEN u.monthly_salary IS NOT NULL THEN u.monthly_salary ELSE COALESCE(u.hourly_rate,70.00)*12 END,
       date_trunc('month',CURRENT_DATE)::date+4,
       CASE WHEN row_number() OVER(PARTITION BY u.tenant_id ORDER BY u.email)%2=0 THEN date_trunc('month',CURRENT_DATE)::date+4 ELSE NULL END,
       CASE WHEN row_number() OVER(PARTITION BY u.tenant_id ORDER BY u.email)%2=0 THEN 'PAID' ELSE 'PENDING' END,
       u.id,cc.id,CASE WHEN u.employment_type='CLT' THEN 'TRANSFER' ELSE 'PIX' END,
       CASE WHEN u.monthly_salary IS NOT NULL THEN 'Remuneração mensal demonstrativa.' ELSE 'Estimativa de 12 horas para demonstração; não constitui folha real.' END,
       (SELECT id FROM app_users owner WHERE owner.tenant_id=u.tenant_id AND owner.role='CLINIC_OWNER' ORDER BY owner.created_at LIMIT 1)
FROM app_users u LEFT JOIN cost_centers cc ON cc.tenant_id=u.tenant_id AND cc.code='PEOP'
WHERE u.tenant_id IN ('10000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000002')
  AND u.active=TRUE AND u.role IN ('CLINIC_ADMIN','COORDINATOR','THERAPIST','RECEPTIONIST','STAFF')
ON CONFLICT(id) DO NOTHING;

-- Despesas operacionais de exemplo.
INSERT INTO financial_entries(id,tenant_id,entry_type,description,category,amount,due_date,paid_at,status,cost_center_id,payment_method,notes,created_by)
SELECT md5('cliniccare-v15-operational:'||t.id::text||':'||v.code)::uuid,t.id,'EXPENSE',v.description,v.category,v.amount,
       date_trunc('month',CURRENT_DATE)::date+v.due_offset,
       CASE WHEN v.paid THEN date_trunc('month',CURRENT_DATE)::date+v.due_offset ELSE NULL END,
       CASE WHEN v.paid THEN 'PAID' ELSE 'PENDING' END,cc.id,v.method,'Despesa fictícia para demonstração do financeiro.',
       (SELECT id FROM app_users owner WHERE owner.tenant_id=t.id AND owner.role='CLINIC_OWNER' ORDER BY owner.created_at LIMIT 1)
FROM tenants t CROSS JOIN (VALUES
 ('rent','Aluguel da clínica','Infraestrutura',2800.00,5,TRUE,'TRANSFER','INFRA'),
 ('utilities','Água, energia e internet','Infraestrutura',620.00,12,FALSE,'PIX','INFRA'),
 ('supplies','Materiais terapêuticos','Materiais',430.00,18,FALSE,'PIX','ADMIN'),
 ('software','Sistemas e licenças','Tecnologia',189.90,8,TRUE,'CARD','ADMIN')
) v(code,description,category,amount,due_offset,paid,method,cost_code)
LEFT JOIN cost_centers cc ON cc.tenant_id=t.id AND cc.code=v.cost_code
WHERE t.id IN ('10000000-0000-4000-8000-000000000001','10000000-0000-4000-8000-000000000002')
ON CONFLICT(id) DO NOTHING;

DO $$ DECLARE t TEXT; BEGIN
  FOREACH t IN ARRAY ARRAY['units','sectors','specialties','patients','patient_provider_links','appointments','clinical_records','clinical_attachments','cost_centers','financial_entries','catalog_records','consents'] LOOP
    EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY', t);
  END LOOP;
END $$;
