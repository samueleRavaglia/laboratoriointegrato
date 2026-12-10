-- Permessi dell'API Spring Boot sul database (F-20, COM-06; SECURITY.md, minimo privilegio).
-- Come R__90_ruoli.sql: qui solo un ruolo di gruppo senza login e senza password. L'utenza con login
-- "arcade_api" la crea scripts/crea-utenti-db.sh leggendo API_DB_PASSWORD da .env, e riceve questo ruolo
-- piu' arcade_mart_lettura per le letture.
--
--   arcade_api_scrittura   le scritture che arrivano dalla Power Platform attraverso l'API (D7).
--                          Oggi POST /contratti (COM-06): legge quello che serve a validare il contratto
--                          e inserisce espositori nuovi, contratti e righe. Niente UPDATE ne' DELETE:
--                          l'API non modifica ne' cancella contratti (D-API-4).
--                          POST /varchi/letture (STF-05): esegue core.registra_lettura() e legge varchi
--                          e letture gia' registrate.
--                          Account espositori (POR-06): li crea con il contratto e li legge al login.
--                          POST /pagamenti (COM-12): inserisce e aggiorna acconti e saldi.
--                          POST /stand/{codice}/scansioni (POR-03): esegue core.registra_scansione(), senza
--                          accesso diretto alle scansioni ne' alle email.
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

-- POST /varchi/letture (STF-05): la regola che classifica le letture e' core.registra_lettura() (V5), la stessa
-- del caricamento dai file. La funzione legge core.biglietto e scrive in core.ingresso e qualita.anomalia:
-- invece di dare all'API questi permessi, la funzione gira con i diritti del suo proprietario (SECURITY DEFINER),
-- come un'operazione "sigillata": l'API puo' solo chiamarla, non toccare quelle tabelle in altri modi.
-- search_path fisso: con SECURITY DEFINER evita che chi chiama faccia trovare alla funzione tabelle sue.
-- Il caricamento dai file non cambia: gira gia' come proprietario.
ALTER FUNCTION core.registra_lettura(smallint, text, text, timestamptz, boolean, text, integer)
    SECURITY DEFINER SET search_path = pg_catalog, pg_temp;
-- Una funzione in PostgreSQL e' eseguibile da tutti (PUBLIC) se non lo si toglie: con SECURITY DEFINER
-- vorrebbe dire scrivere in core per chiunque si colleghi. La puo' eseguire solo l'API.
REVOKE EXECUTE ON FUNCTION core.registra_lettura(smallint, text, text, timestamptz, boolean, text, integer) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION core.registra_lettura(smallint, text, text, timestamptz, boolean, text, integer)
    TO arcade_api_scrittura;
-- Validazione dei varchi e riconoscimento delle letture gia' arrivate (D-API-3, stessa chiave della regola A23).
GRANT SELECT ON core.varco, core.ingresso TO arcade_api_scrittura;

-- Account espositori (POR-06, V10): POST /contratti crea l'account del nuovo espositore senza password;
-- /auth/login legge l'hash per verificare la password. Niente UPDATE ne' DELETE: le password le imposta
-- solo lo staff (core.imposta_password_espositore, non eseguibile dall'API).
GRANT SELECT ON core.account_espositore TO arcade_api_scrittura;
GRANT INSERT (username, id_espositore, origine) ON core.account_espositore TO arcade_api_scrittura;

-- POST /pagamenti (COM-12): un acconto o un saldo 2026 arrivato da Power Automate. Chiave (id_contratto, tipo):
-- il primo invio inserisce, i successivi aggiornano scadenza, data di pagamento e importo. L'UPDATE e' limitato
-- a queste colonne (un pagamento non cambia contratto ne' tipo) e non c'e' DELETE. Lo stato non si salva:
-- lo calcola mart.pagamenti_stato.
GRANT SELECT, INSERT ON core.pagamento TO arcade_api_scrittura;
GRANT UPDATE (scadenza, pagato_il, importo_eur) ON core.pagamento TO arcade_api_scrittura;

-- POST /stand/{codice}/scansioni (POR-03): la scansione allo stand la registra core.registra_scansione() (V13), con
-- i diritti del suo proprietario come core.registra_lettura(). Scrive la scansione, la visita per ora e, solo per
-- un adulto con consenso, l'email in core.persona_contatto e il contatto: l'API non ha nessun permesso su quelle
-- tabelle, quindi non puo' leggere le email ne' scrivere un contatto senza le tutele della funzione.
ALTER FUNCTION core.registra_scansione(uuid, smallint, text, timestamptz, text, text, text, boolean, text, text)
    SECURITY DEFINER SET search_path = pg_catalog, pg_temp;
REVOKE EXECUTE ON FUNCTION core.registra_scansione(uuid, smallint, text, timestamptz, text, text, text, boolean, text, text)
    FROM PUBLIC;
GRANT EXECUTE ON FUNCTION core.registra_scansione(uuid, smallint, text, timestamptz, text, text, text, boolean, text, text)
    TO arcade_api_scrittura;
-- Validazione prima della funzione, per rispondere 422 con il campo sbagliato: province ammesse
-- (stand, edizioni e contratti li legge gia' per POST /contratti).
GRANT SELECT ON core.provincia TO arcade_api_scrittura;

-- POST /biglietti: l'acquisto dal sito. L'API inserisce i biglietti ma continua a non leggerli,
-- modificarli o cancellarli.
GRANT INSERT ON core.biglietto TO arcade_api_scrittura;

-- POST /varchi/letture: tipo e validita' del biglietto mostrati dall'app dei varchi (V14).
-- L'API puo' solo eseguire la funzione, non leggere core.biglietto direttamente.
GRANT EXECUTE ON FUNCTION core.dettaglio_biglietto(smallint, text) TO arcade_api_scrittura;
