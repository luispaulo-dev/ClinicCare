-- Grants mínimos do runtime: a aplicação não apaga identidade, sessão,
-- clínica, assinatura nem plano, e não escreve no catálogo de planos.
-- (A mesma sala pode ter vários profissionais; nada aqui mexe na agenda.)
DO $$
BEGIN
  IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'cliniccare_app') THEN
    REVOKE DELETE ON app_users, refresh_tokens, tenants, subscriptions, plans FROM cliniccare_app;
    REVOKE INSERT, UPDATE, DELETE ON plans FROM cliniccare_app;
  END IF;
END $$;
