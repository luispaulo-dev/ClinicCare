-- O cadastro autônomo de pacientes depende do Portal do Paciente.
-- Habilita o recurso nos planos existentes do MVP local para que a conta criada
-- possa acessar a agenda pública, documentos e informações do próprio cadastro.
UPDATE plans
SET features = jsonb_set(COALESCE(features, '{}'::jsonb), '{portal}', 'true'::jsonb, true)
WHERE code IN ('BASIC', 'PRO', 'ENTERPRISE');
