-- O usuário de runtime (cliniccare_app) não é proprietário das tabelas e não possui BYPASSRLS.
-- O contexto é definido por TenantScope dentro de cada transação.
DO $$ DECLARE t TEXT; BEGIN
  FOREACH t IN ARRAY ARRAY['subscriptions','units','sectors','specialties','patients','patient_provider_links','appointments','clinical_records','clinical_attachments','cost_centers','financial_entries','notifications','catalog_records','audit_events','consents'] LOOP
    EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY', t);
  END LOOP;
END $$;
