-- Permessi dell'API Spring Boot sul database (F-20, COM-06; SECURITY.md, minimo privilegio).
-- Come R__90_ruoli.sql: qui solo un ruolo di gruppo senza login e senza password. L'utenza con login
-- "arcade_api" la crea scripts/crea-utenti-db.sh leggendo API_DB_PASSWORD da .env, e riceve questo ruolo
-- piu' arcade_mart_lettura per le letture.
--
--   arcade_api_scrittura   le scritture che arrivano dalla Power Platform attraverso l'API (D7).
--                          Oggi POST /contratti (COM-06): legge quello che serve a validare il contratto
--                          e inserisce espositori nuovi, contratti e righe. Niente UPDATE ne' DELETE:
--                          l'API non modifica ne' cancella contratti (D-API-4).
--                          Le altre scritture (pagamenti, letture varchi, scansioni) si aggiungono qui
--                          con le loro task.
--
-- Il ruolo esiste a livello di server: il file e' ripetibile e non fallisce se c'e' gia'.

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'arcade_api_scrittura') THEN
        CREATE ROLE arcade_api_scrittura NOLOGIN;
    END IF;
END $$;
COMMENT ON ROLE arcade_api_scrittura IS 'Scritture dell''API in core (COM-06): solo SELECT e INSERT sulle tabelle dei contratti';

GRANT USAGE ON SCHEMA core TO arcade_api_scrittura;

-- POST /contratti: edizione e stand per le validazioni, espositore per riconoscere quelli gia' presenti,
-- contratto e righe per l'idempotenza (lo stesso contratto inviato di nuovo risponde 200).
-- Le colonne referente ed email_referente non sono lette dall'API (restano nel back-office).
GRANT SELECT ON core.edizione, core.stand TO arcade_api_scrittura;
GRANT SELECT (id, ragione_sociale, partita_iva, settore, citta) ON core.espositore TO arcade_api_scrittura;
GRANT SELECT ON core.contratto, core.riga_contratto TO arcade_api_scrittura;
GRANT INSERT (id, ragione_sociale, partita_iva, settore, citta) ON core.espositore TO arcade_api_scrittura;
GRANT INSERT ON core.contratto, core.riga_contratto TO arcade_api_scrittura;
