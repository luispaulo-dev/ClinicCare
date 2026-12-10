-- Reproduz o papel de execução restrito usado no docker-compose de desenvolvimento.
DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'cliniccare_app') THEN
    CREATE ROLE cliniccare_app LOGIN PASSWORD 'cliniccare_app_dev' NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT NOBYPASSRLS;
  END IF;
END
$$;
GRANT CONNECT ON DATABASE cliniccare TO cliniccare_app;
GRANT USAGE ON SCHEMA public TO cliniccare_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO cliniccare_app;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO cliniccare_app;
ALTER DEFAULT PRIVILEGES FOR ROLE cliniccare IN SCHEMA public
  GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO cliniccare_app;
ALTER DEFAULT PRIVILEGES FOR ROLE cliniccare IN SCHEMA public
  GRANT USAGE, SELECT ON SEQUENCES TO cliniccare_app;
