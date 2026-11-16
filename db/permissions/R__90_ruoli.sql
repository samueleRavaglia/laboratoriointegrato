-- Ruoli del database con il minimo privilegio (F-20, DIR-03; SECURITY.md).
-- Qui stanno solo ruoli di gruppo senza login e senza password: le utenze con password le crea
-- scripts/crea-utenti-db.sh leggendo le password da .env, cosi' nessun segreto entra in Git.
--
--   arcade_mart_lettura   legge le viste mart e nient'altro. E' il ruolo di Power BI (DIR-03) e delle letture dell'API.
--                         Non vede core, staging, qualita: i dati personali (referente, email dei contatti) stanno li'.
--                         Le viste mart girano con i diritti del proprietario (arcade), quindi leggerle non richiede
--                         permessi sulle tabelle core che usano.
--
-- I ruoli esistono a livello di server, non di database: il file e' ripetibile e non fallisce se ci sono gia'.

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'arcade_mart_lettura') THEN
        CREATE ROLE arcade_mart_lettura NOLOGIN;
    END IF;
END $$;
COMMENT ON ROLE arcade_mart_lettura IS 'Sola lettura sulle viste mart: Power BI e letture API. Nessun accesso a core, staging, qualita';

-- Nessun accesso implicito agli strati interni.
REVOKE ALL ON SCHEMA staging, core, qualita FROM PUBLIC;
REVOKE ALL ON SCHEMA mart FROM PUBLIC;

GRANT USAGE ON SCHEMA mart TO arcade_mart_lettura;
GRANT SELECT ON ALL TABLES IN SCHEMA mart TO arcade_mart_lettura;   -- ALL TABLES comprende le viste

-- Le viste mart vengono ricreate (DROP + CREATE) quando cambia il loro file: Flyway rilancia solo quel file,
-- non questo. I privilegi di default fanno si' che ogni vista creata da qui in avanti in mart sia gia' leggibile.
ALTER DEFAULT PRIVILEGES IN SCHEMA mart GRANT SELECT ON TABLES TO arcade_mart_lettura;
