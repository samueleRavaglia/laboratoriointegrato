-- t013: scansioni allo stand (POR-03, core.registra_scansione). Dati sintetici, edizione 2026; il test non lascia dati.
-- Stand TS1 venduto a TSA nel 2026; stand TS2 senza espositore nel 2026. Tutte le scansioni alle 11:xx del 19/12/2026.
DO $$
BEGIN
    INSERT INTO core.provincia VALUES ('MI', 'Milano'), ('ND', 'Non dichiarata') ON CONFLICT DO NOTHING;
    INSERT INTO core.espositore (id, ragione_sociale) VALUES ('TSA', 'Scansioni A');
    INSERT INTO core.stand (codice, padiglione, mq, posizione, attivo_dal)
    VALUES ('TS1', 'P3', 16, 'linea', 2026), ('TS2', 'P3', 16, 'linea', 2026);
    INSERT INTO core.contratto (id, edizione, id_espositore, codice_stand, data_firma, imponibile_listino_eur,
                                sconto_pct, imponibile_eur, rinnovo, origine)
    VALUES ('T013-C1', 2026, 'TSA', 'TS1', '2026-11-02', 5000, 0, 5000, false, 'power_apps');
END $$;

-- 1. Adulto con consenso ed email: nuova scansione, una visita, un contatto con lo stesso id; l'email solo in persona_contatto
DO $$
DECLARE
    r record;
BEGIN
    SELECT * INTO r FROM core.registra_scansione('00000000-0000-4000-8000-000000000131', 2026::smallint, 'TS1',
        '2026-12-19 11:05+01', 'T26000001', '25-34', 'MI', true, ' T013-Uno@Esempio.invalid ', 'Giochi indie');
    IF NOT r.nuova OR r.codice_stand <> 'TS1' OR r.minore OR NOT r.contatto_registrato THEN
        RAISE EXCEPTION 'adulto con consenso: atteso nuova, non minore, contatto registrato; ottenuto %', r;
    END IF;
    IF (SELECT scansioni FROM core.visita_stand_oraria WHERE codice_stand = 'TS1') <> 1 THEN
        RAISE EXCEPTION 'la scansione non ha aggiunto la visita delle 11';
    END IF;
    IF (SELECT ora_inizio FROM core.visita_stand_oraria WHERE codice_stand = 'TS1') <> timestamptz '2026-12-19 11:00+01' THEN
        RAISE EXCEPTION 'la visita non e'' nell''ora di Milano della scansione';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM core.contatto_stand k JOIN core.persona_contatto p ON p.id = k.id_persona
                   WHERE k.id = '00000000-0000-4000-8000-000000000131' AND p.email = 't013-uno@esempio.invalid'
                     AND k.id_espositore = 'TSA' AND k.consenso_marketing) THEN
        RAISE EXCEPTION 'contatto mancante, o email non normalizzata (spazi e maiuscole)';
    END IF;
END $$;

-- 2. Stessa scansione rimandata dall'app: risposta uguale, nuova = false, niente doppioni
DO $$
DECLARE
    r record;
BEGIN
    SELECT * INTO r FROM core.registra_scansione('00000000-0000-4000-8000-000000000131', 2026::smallint, 'TS1',
        '2026-12-19 11:05+01', 'T26000001', '25-34', 'MI', true, 't013-uno@esempio.invalid', 'Giochi indie');
    IF r.nuova OR NOT r.contatto_registrato THEN
        RAISE EXCEPTION 'nuovo invio: atteso nuova = false con l''esito salvato; ottenuto %', r;
    END IF;
    IF (SELECT scansioni FROM core.visita_stand_oraria WHERE codice_stand = 'TS1') <> 1
       OR (SELECT count(*) FROM core.scansione_stand WHERE codice_stand = 'TS1') <> 1
       OR (SELECT count(*) FROM core.contatto_stand WHERE codice_stand = 'TS1') <> 1 THEN
        RAISE EXCEPTION 'il nuovo invio e'' stato contato due volte';
    END IF;
END $$;

-- 3. 14-17 con consenso ed email: minore, nessun contatto, l'email non si salva da nessuna parte (A18)
DO $$
DECLARE
    r record;
BEGIN
    SELECT * INTO r FROM core.registra_scansione('00000000-0000-4000-8000-000000000132', 2026::smallint, 'TS1',
        '2026-12-19 11:20+01', 'T26000002', '14-17', 'MI', true, 't013-minore@esempio.invalid', NULL);
    IF NOT r.nuova OR NOT r.minore OR r.contatto_registrato THEN
        RAISE EXCEPTION 'minore: atteso minore e nessun contatto; ottenuto %', r;
    END IF;
    IF EXISTS (SELECT 1 FROM core.persona_contatto WHERE email = 't013-minore@esempio.invalid') THEN
        RAISE EXCEPTION 'l''email di un minore e'' stata salvata';
    END IF;
END $$;

-- 4. Adulto senza consenso, con email e senza provincia: visita si', contatto no, email non salvata, provincia ND
DO $$
DECLARE
    r record;
BEGIN
    SELECT * INTO r FROM core.registra_scansione('00000000-0000-4000-8000-000000000133', 2026::smallint, 'TS1',
        '2026-12-19 11:40+01', NULL, '45+', NULL, false, 't013-senza@esempio.invalid', NULL);
    IF NOT r.nuova OR r.minore OR r.contatto_registrato THEN
        RAISE EXCEPTION 'senza consenso: atteso nessun contatto; ottenuto %', r;
    END IF;
    IF EXISTS (SELECT 1 FROM core.persona_contatto WHERE email = 't013-senza@esempio.invalid') THEN
        RAISE EXCEPTION 'l''email senza consenso e'' stata salvata';
    END IF;
    IF (SELECT provincia FROM core.scansione_stand WHERE id = '00000000-0000-4000-8000-000000000133') <> 'ND' THEN
        RAISE EXCEPTION 'provincia mancante: attesa ND';
    END IF;
    IF (SELECT scansioni FROM core.visita_stand_oraria WHERE codice_stand = 'TS1') <> 3 THEN
        RAISE EXCEPTION 'tre scansioni nella stessa ora: attese 3 visite';
    END IF;
END $$;

-- 5. La stessa persona a un'altra ora: una sola email, due contatti; la nuova ora ha la sua riga
DO $$
BEGIN
    PERFORM core.registra_scansione('00000000-0000-4000-8000-000000000134', 2026::smallint, 'TS1',
        '2026-12-19 12:10+01', NULL, '25-34', 'MI', true, 't013-uno@esempio.invalid', NULL);
    IF (SELECT count(*) FROM core.persona_contatto WHERE email = 't013-uno@esempio.invalid') <> 1
       OR (SELECT count(*) FROM core.contatto_stand WHERE codice_stand = 'TS1') <> 2 THEN
        RAISE EXCEPTION 'stessa email: attesa una persona e due contatti';
    END IF;
    IF (SELECT scansioni FROM core.visita_stand_oraria WHERE codice_stand = 'TS1' AND ora_inizio = '2026-12-19 12:00+01') <> 1 THEN
        RAISE EXCEPTION 'la scansione delle 12:10 non e'' nell''ora delle 12';
    END IF;
    -- portale e cruscotto leggono le viste mart: la scansione si vede senza altri passaggi
    IF (SELECT sum(visite) FROM mart.visite_stand_oraria WHERE codice_stand = 'TS1' AND edizione = 2026) <> 4
       OR (SELECT contatti_esportabili FROM mart.contatti_stand WHERE codice_stand = 'TS1' AND edizione = 2026) <> 2 THEN
        RAISE EXCEPTION 'le viste mart non vedono le scansioni: attese 4 visite e 2 contatti esportabili';
    END IF;
END $$;

-- 6. Stand senza espositore nell'edizione: errore, nessuna scrittura
DO $$
BEGIN
    BEGIN
        PERFORM core.registra_scansione('00000000-0000-4000-8000-000000000135', 2026::smallint, 'TS2',
            '2026-12-19 11:00+01', NULL, '25-34', 'MI', false, NULL, NULL);
        RAISE EXCEPTION 'scansione accettata su uno stand senza espositore';
    EXCEPTION WHEN raise_exception THEN
        IF SQLERRM NOT LIKE 'Lo stand TS2 non ha un espositore nel 2026%' THEN
            RAISE;
        END IF;
    END;
    IF EXISTS (SELECT 1 FROM core.scansione_stand WHERE codice_stand = 'TS2') THEN
        RAISE EXCEPTION 'scansione scritta su uno stand senza espositore';
    END IF;
END $$;

-- 7. L'API esegue la funzione ma non tocca scansioni, contatti ed email in altro modo; nessun altro la esegue
DO $$
DECLARE
    f text := 'core.registra_scansione(uuid, smallint, text, timestamptz, text, text, text, boolean, text, text)';
BEGIN
    IF NOT has_function_privilege('arcade_api_scrittura', f, 'EXECUTE') THEN
        RAISE EXCEPTION 'arcade_api_scrittura non puo'' eseguire core.registra_scansione';
    END IF;
    IF has_function_privilege('arcade_mart_lettura', f, 'EXECUTE') OR has_function_privilege('arcade_portale', f, 'EXECUTE') THEN
        RAISE EXCEPTION 'core.registra_scansione e'' eseguibile da chi non deve (PUBLIC, mart o portale)';
    END IF;
    IF NOT (SELECT prosecdef FROM pg_proc WHERE oid = f::regprocedure) THEN
        RAISE EXCEPTION 'core.registra_scansione deve essere SECURITY DEFINER';
    END IF;
    IF has_table_privilege('arcade_api_scrittura', 'core.scansione_stand', 'SELECT')
       OR has_table_privilege('arcade_api_scrittura', 'core.scansione_stand', 'INSERT')
       OR has_table_privilege('arcade_api_scrittura', 'core.contatto_stand', 'INSERT')
       OR has_table_privilege('arcade_api_scrittura', 'core.persona_contatto', 'SELECT')
       OR has_table_privilege('arcade_api_scrittura', 'core.visita_stand_oraria', 'INSERT') THEN
        RAISE EXCEPTION 'arcade_api_scrittura scrive scansioni o contatti, o legge le email, senza passare dalla funzione';
    END IF;
END $$;

SET ROLE arcade_api_scrittura;
DO $$
DECLARE
    r record;
BEGIN
    SELECT * INTO r FROM core.registra_scansione('00000000-0000-4000-8000-000000000136', 2026::smallint, 'TS1',
        '2026-12-19 12:30+01', NULL, '18-24', 'MI', true, 't013-api@esempio.invalid', NULL);
    IF NOT r.contatto_registrato THEN
        RAISE EXCEPTION 'con il ruolo dell''API la funzione non registra il contatto';
    END IF;
END $$;
RESET ROLE;

-- pulizia
DO $$
BEGIN
    DELETE FROM core.contatto_stand WHERE codice_stand = 'TS1';
    DELETE FROM core.persona_contatto WHERE email LIKE 't013-%@esempio.invalid';
    DELETE FROM core.visita_stand_oraria WHERE codice_stand = 'TS1';
    DELETE FROM core.scansione_stand WHERE codice_stand = 'TS1';
    DELETE FROM core.contratto WHERE id = 'T013-C1';
    DELETE FROM core.stand WHERE codice IN ('TS1', 'TS2');
    DELETE FROM core.espositore WHERE id = 'TSA';
END $$;
