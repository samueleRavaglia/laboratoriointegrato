-- Utenze con login del database (F-20, DIR-03). Lanciato da scripts/crea-utenti-db.sh, che passa la password
-- come variabile psql presa da .env: la password non entra mai in Git ne' nelle migrazioni.
-- Ripetibile: se l'utenza esiste aggiorna solo password e ruoli.
--
--   powerbi   Power BI Desktop (DIR-03): legge solo le viste mart (ruolo arcade_mart_lettura)

SELECT 'CREATE ROLE powerbi LOGIN'
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'powerbi') \gexec

ALTER ROLE powerbi WITH LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE INHERIT CONNECTION LIMIT 5 PASSWORD :'powerbi_password';
GRANT arcade_mart_lettura TO powerbi;
ALTER ROLE powerbi SET search_path = mart;
ALTER ROLE powerbi SET default_transaction_read_only = on;
COMMENT ON ROLE powerbi IS 'Power BI Desktop: sola lettura sulle viste mart (DIR-03)';

\echo 'Utenza powerbi pronta: sola lettura sulle viste mart.'
