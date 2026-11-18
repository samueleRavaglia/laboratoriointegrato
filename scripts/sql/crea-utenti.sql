-- Utenze con login del database (F-20, DIR-03). Lanciato da scripts/crea-utenti-db.sh, che passa la password
-- come variabile psql presa da .env: la password non entra mai in Git ne' nelle migrazioni.
-- Ripetibile: se l'utenza esiste aggiorna solo password e ruoli.
--
--   powerbi      Power BI Desktop (DIR-03): legge solo le viste mart (ruolo arcade_mart_lettura)
--   arcade_api   API Spring Boot (COM-06): legge mart e scrive i contratti (ruoli arcade_mart_lettura
--                e arcade_api_scrittura, db/permissions/R__91_api.sql; arcade_portale per il portale, R__92)

SELECT 'CREATE ROLE powerbi LOGIN'
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'powerbi') \gexec

ALTER ROLE powerbi WITH LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE INHERIT CONNECTION LIMIT 5 PASSWORD :'powerbi_password';
GRANT arcade_mart_lettura TO powerbi;
ALTER ROLE powerbi SET search_path = mart;
ALTER ROLE powerbi SET default_transaction_read_only = on;
COMMENT ON ROLE powerbi IS 'Power BI Desktop: sola lettura sulle viste mart (DIR-03)';

\echo 'Utenza powerbi pronta: sola lettura sulle viste mart.'

SELECT 'CREATE ROLE arcade_api LOGIN'
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'arcade_api') \gexec

ALTER ROLE arcade_api WITH LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE INHERIT CONNECTION LIMIT 20 PASSWORD :'api_password';
GRANT arcade_mart_lettura, arcade_api_scrittura TO arcade_api;
-- Area espositori (POR-08): l'API passa a questo ruolo (SET LOCAL ROLE) per ogni lettura del portale.
GRANT arcade_portale TO arcade_api;
COMMENT ON ROLE arcade_api IS 'API Spring Boot: letture su mart, scritture dei contratti in core (COM-06)';

\echo 'Utenza arcade_api pronta: letture mart e scritture dei contratti.'
