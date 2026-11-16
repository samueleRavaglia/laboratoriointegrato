-- t008: viste del portale espositori (POR-12). Dati sintetici, edizione 2026, giorno 18/12.
-- Scenario: sei stand in P1 (TS1-TS6) e uno in P2 (TS7), tutti venduti. Scanner su TS1-TS5 e TS7; TS6 senza scanner.
--   10:00  TS1-TS5 con 10, 20, 30, 40, 50 visite  -> media P1 = 30, campione 5 (>= 5)
--   11:00  solo TS1-TS4 con dati                   -> campione 4: media NULL
--   12:00  TS2-TS5 con dati, TS1 no                -> visite di TS1 NULL (A15), non 0
-- Contatti di TS1: 12 adulti con consenso (MI), 3 di 14-17 con consenso, 2 adulti senza consenso.
DO $$
DECLARE
    g1 constant date := '2026-12-18';
    n  numeric;
    t  text;
BEGIN
    INSERT INTO core.provincia VALUES ('ND', 'Non dichiarata'), ('MI', 'Milano') ON CONFLICT DO NOTHING;
    INSERT INTO core.espositore (id, ragione_sociale)
    SELECT 'TX' || k, 'Test ' || k FROM generate_series(1, 7) AS k;
    INSERT INTO core.stand (codice, padiglione, mq, posizione, attivo_dal)
    SELECT 'TS' || k, CASE WHEN k = 7 THEN 'P2' ELSE 'P1' END, 16, 'linea', 2026 FROM generate_series(1, 7) AS k;
    INSERT INTO core.contratto (id, edizione, id_espositore, codice_stand, data_firma, imponibile_listino_eur,
                                sconto_pct, imponibile_eur, rinnovo, origine)
    SELECT 'TK' || k, 2026, 'TX' || k, 'TS' || k, '2026-06-01', 3000, 0, 3000, false, 'power_apps'
    FROM generate_series(1, 7) AS k;

    INSERT INTO core.visita_stand_oraria (codice_stand, edizione, ora_inizio, scansioni, sorgente)
    SELECT 'TS' || k, 2026, (g1 + time '10:00') AT TIME ZONE 'Europe/Rome', 10 * k, 'test' FROM generate_series(1, 5) AS k
    UNION ALL
    SELECT 'TS' || k, 2026, (g1 + time '11:00') AT TIME ZONE 'Europe/Rome', 5, 'test' FROM generate_series(1, 4) AS k
    UNION ALL
    SELECT 'TS' || k, 2026, (g1 + time '12:00') AT TIME ZONE 'Europe/Rome', 7, 'test' FROM generate_series(2, 5) AS k
    UNION ALL
    SELECT 'TS7', 2026, (g1 + time '10:00') AT TIME ZONE 'Europe/Rome', 99, 'test';

    INSERT INTO core.persona_contatto (email)
    SELECT 'p' || k || '@test.invalid' FROM generate_series(1, 17) AS k;
    INSERT INTO core.contatto_stand (id, codice_stand, edizione, id_espositore, id_persona, raccolto_il, fascia_eta,
                                     provincia, consenso_marketing, sorgente)
    SELECT 'TL' || k, 'TS1', 2026, 'TX1', p.id, (g1 + time '10:30') AT TIME ZONE 'Europe/Rome',
           CASE WHEN k <= 12 THEN '18-24' WHEN k <= 15 THEN '14-17' ELSE '25-34' END,
           CASE WHEN k <= 12 THEN 'MI' ELSE 'ND' END,
           k <= 15, 'test'
    FROM generate_series(1, 17) AS k
    JOIN core.persona_contatto p ON p.email = 'p' || k || '@test.invalid';

    -- ------------------------------------------------------------ visite
    SELECT count(*) INTO n FROM mart.visite_stand_oraria WHERE edizione = 2026 AND codice_stand = 'TS1';
    IF n <> 30 THEN RAISE EXCEPTION 'fasce di TS1: attese 30 (3 giorni x 10 ore), ottenute %', n; END IF;

    SELECT visite INTO n FROM mart.visite_stand_oraria WHERE codice_stand = 'TS1' AND data = g1 AND ora = 12;
    IF n IS NOT NULL THEN RAISE EXCEPTION 'TS1 ore 12 senza dato: atteso NULL (A15), ottenuto %', n; END IF;

    SELECT count(*) INTO n FROM mart.visite_stand_oraria WHERE codice_stand = 'TS6' AND con_scanner;
    IF n <> 0 THEN RAISE EXCEPTION 'TS6 senza scanner: con_scanner atteso false (A16)'; END IF;

    SELECT sum(visite) INTO n FROM mart.visite_stand_oraria WHERE edizione = 2026;
    IF n <> (SELECT sum(scansioni) FROM core.visita_stand_oraria WHERE edizione = 2026) THEN
        RAISE EXCEPTION 'somma delle visite (%) diversa da core.visita_stand_oraria', n;
    END IF;

    -- ------------------------------------------------------------ confronto con la media del padiglione
    SELECT media_padiglione INTO n FROM mart.confronto_padiglione_stand WHERE codice_stand = 'TS1' AND data = g1 AND ora = 10;
    IF n <> 30 THEN RAISE EXCEPTION 'media P1 ore 10: attesa 30 (5 stand), ottenuta %', n; END IF;

    SELECT media_padiglione INTO n FROM mart.confronto_padiglione_stand WHERE codice_stand = 'TS1' AND data = g1 AND ora = 11;
    IF n IS NOT NULL THEN RAISE EXCEPTION 'media P1 ore 11 con 4 stand: attesa NULL, ottenuta %', n; END IF;

    SELECT media_padiglione INTO n FROM mart.confronto_padiglione_stand WHERE codice_stand = 'TS7' AND data = g1 AND ora = 10;
    IF n IS NOT NULL THEN RAISE EXCEPTION 'media P2 con un solo stand: attesa NULL, ottenuta %', n; END IF;

    SELECT count(*) INTO n FROM mart.confronto_padiglione_stand WHERE codice_stand = 'TS6';
    IF n <> 0 THEN RAISE EXCEPTION 'TS6 senza scanner non deve comparire nel confronto, righe %', n; END IF;

    UPDATE core.parametro SET valore = 4 WHERE chiave = 'min_stand_confronto';
    SELECT media_padiglione INTO n FROM mart.confronto_padiglione_stand WHERE codice_stand = 'TS1' AND data = g1 AND ora = 11;
    IF EXISTS (SELECT 1 FROM core.parametro WHERE chiave = 'min_stand_confronto') AND n IS DISTINCT FROM 5 THEN
        RAISE EXCEPTION 'con min_stand_confronto = 4 la media ore 11 e'' 5, ottenuta %', n;
    END IF;
    UPDATE core.parametro SET valore = 5 WHERE chiave = 'min_stand_confronto';

    -- ------------------------------------------------------------ contatti
    SELECT contatti_raccolti * 10000 + contatti_esportabili * 100 + contatti_minori * 10 + contatti_senza_consenso INTO n
    FROM mart.contatti_stand WHERE codice_stand = 'TS1';
    IF n <> 171232 THEN
        RAISE EXCEPTION 'TS1: attesi 17 raccolti, 12 esportabili, 3 minori, 2 senza consenso (171232), ottenuto %', n;
    END IF;

    SELECT contatti_raccolti INTO n FROM mart.contatti_stand WHERE codice_stand = 'TS6';
    IF n IS NOT NULL THEN RAISE EXCEPTION 'TS6 senza scanner: contatti attesi NULL (A16), ottenuti %', n; END IF;

    SELECT contatti_raccolti INTO n FROM mart.contatti_stand WHERE codice_stand = 'TS2';
    IF n <> 0 THEN RAISE EXCEPTION 'TS2 con scanner e senza contatti: attesi 0, ottenuti %', n; END IF;

    -- ------------------------------------------------------------ profilo con celle oscurate (soglia 10)
    SELECT contatti INTO n FROM mart.contatti_stand_profilo
    WHERE codice_stand = 'TS1' AND dimensione = 'fascia_eta' AND valore = '18-24';
    IF n <> 12 THEN RAISE EXCEPTION 'profilo 18-24: attesi 12 (sopra soglia), ottenuti %', n; END IF;

    IF EXISTS (SELECT 1 FROM mart.contatti_stand_profilo WHERE codice_stand = 'TS1' AND valore IN ('14-17', '25-34')) THEN
        RAISE EXCEPTION 'celle sotto soglia (14-17, 25-34) non devono comparire da sole';
    END IF;

    SELECT string_agg(coalesce(contatti::text, 'NULL') || ':' || oscurato, '') INTO t FROM mart.contatti_stand_profilo
    WHERE codice_stand = 'TS1' AND dimensione = 'fascia_eta' AND valore = 'altre';
    IF t IS DISTINCT FROM 'NULL:true' THEN RAISE EXCEPTION 'riga "altre" con 5 contatti: attesa oscurata, ottenuto %', t; END IF;

    -- nessuna email in nessuna vista del portale
    IF EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = 'mart' AND column_name ~* 'email') THEN
        RAISE EXCEPTION 'una vista mart espone una colonna email';
    END IF;

    -- ------------------------------------------------------------ pulizia
    DELETE FROM core.contatto_stand WHERE sorgente = 'test';
    DELETE FROM core.persona_contatto WHERE email LIKE '%@test.invalid';
    DELETE FROM core.visita_stand_oraria WHERE sorgente = 'test';
    DELETE FROM core.contratto WHERE id LIKE 'TK%';
    DELETE FROM core.stand WHERE codice LIKE 'TS%';
    DELETE FROM core.espositore WHERE id LIKE 'TX%';
END $$;
