-- t005: viste commerciali e biglietti per giorno di acquisto (DIR-04). Dati sintetici, edizioni 2025 e 2026.
-- Scenario:
--   stand    TP1A P1 20 m2, TP1B P1 30 m2, TP2A P2 50 m2 (dal 2025); TP2B P2 100 m2 (dal 2026)
--   2025     TE1 su TP1A 4.000, TE2 su TP1B 6.000, TE3 su TP2A 5.000
--   2026     TE1 su TP1A 4.400 (rinnovo), TE4 su TP2B 9.000 (nuovo)
--   scanner  solo TP1A nel 2026: 100 scansioni, 3 contatti (uno 14-17 con consenso, uno senza consenso, uno valido)
-- Le date dei pagamenti sono relative a oggi, cosi' lo stato non dipende dal giorno in cui gira il test.
-- Lo stato_dati delle edizioni dipende da oggi, quindi il test non lo controlla.
DO $$
DECLARE
    oggi constant date := current_date;
    n    numeric;
    t    text;
BEGIN
    INSERT INTO core.provincia VALUES ('ND', 'Non dichiarata') ON CONFLICT DO NOTHING;
    INSERT INTO core.tipo_biglietto VALUES ('TEST') ON CONFLICT DO NOTHING;
    INSERT INTO core.listino_voce (edizione, codice, voce, unita, prezzo_unitario_eur)
    VALUES (2026, 'COND-ACCONTO', 'Acconto alla firma', '%', 0.30) ON CONFLICT DO NOTHING;

    INSERT INTO core.stand (codice, padiglione, mq, posizione, attivo_dal) VALUES
        ('TP1A', 'P1', 20, 'linea', 2025), ('TP1B', 'P1', 30, 'angolo', 2025),
        ('TP2A', 'P2', 50, 'linea', 2025), ('TP2B', 'P2', 100, 'isola', 2026);
    INSERT INTO core.espositore (id, ragione_sociale) VALUES
        ('TE1', 'Test Uno'), ('TE2', 'Test Due'), ('TE3', 'Test Tre'), ('TE4', 'Test Quattro');
    INSERT INTO core.contratto (id, edizione, id_espositore, codice_stand, data_firma, imponibile_listino_eur,
                                sconto_pct, imponibile_eur, rinnovo, origine) VALUES
        ('TC25-1', 2025, 'TE1', 'TP1A', '2025-05-01', 4000, 0, 4000, false, 'storico'),
        ('TC25-2', 2025, 'TE2', 'TP1B', '2025-05-02', 6000, 0, 6000, false, 'storico'),
        ('TC25-3', 2025, 'TE3', 'TP2A', '2025-05-03', 5000, 0, 5000, false, 'storico'),
        ('TC26-1', 2026, 'TE1', 'TP1A', '2026-04-01', 4400, 0, 4400, true,  'power_apps'),
        ('TC26-4', 2026, 'TE4', 'TP2B', '2026-04-02', 9000, 0, 9000, false, 'power_apps');

    -- ------------------------------------------------------------ vendite per padiglione
    SELECT saturazione_mq_pct INTO n FROM mart.vendite_padiglione WHERE edizione = 2025 AND padiglione = 'TOTALE';
    IF n <> 100 THEN RAISE EXCEPTION 'saturazione 2025 totale: attesa 100%%, ottenuta %', n; END IF;

    SELECT quota_ricavo_pct INTO n FROM mart.vendite_padiglione WHERE edizione = 2025 AND padiglione = 'P1';
    IF n <> 66.7 THEN RAISE EXCEPTION 'quota ricavo P1 2025: attesa 66,7%%, ottenuta %', n; END IF;

    SELECT ricavo_per_mq_venduto INTO n FROM mart.vendite_padiglione WHERE edizione = 2025 AND padiglione = 'P1';
    IF n <> 200 THEN RAISE EXCEPTION 'ricavo per m2 venduto P1 2025: atteso 200, ottenuto %', n; END IF;

    -- 2026: TP2B esiste solo dal 2026, quindi P2 ha 150 m2 disponibili e 100 venduti
    SELECT saturazione_mq_pct INTO n FROM mart.vendite_padiglione WHERE edizione = 2026 AND padiglione = 'P2';
    IF n <> 66.7 THEN RAISE EXCEPTION 'saturazione P2 2026: attesa 66,7%% (100 su 150 m2), ottenuta %', n; END IF;

    SELECT stand_disponibili INTO n FROM mart.vendite_padiglione WHERE edizione = 2025 AND padiglione = 'P2';
    IF n <> 1 THEN RAISE EXCEPTION 'stand P2 2025: atteso 1 (TP2B non ancora attivo), ottenuti %', n; END IF;

    -- il parametro sui m2 non vendibili di P2 cambia P2 e TOTALE, non P1, senza toccare la vista
    UPDATE core.parametro SET valore = 25 WHERE chiave = 'mq_non_vendibili_p2';
    SELECT saturazione_mq_pct INTO n FROM mart.vendite_padiglione WHERE edizione = 2026 AND padiglione = 'P2';
    IF n <> 80 THEN RAISE EXCEPTION 'saturazione P2 2026 con 25 m2 non vendibili: attesa 80%%, ottenuta %', n; END IF;
    SELECT mq_disponibili INTO n FROM mart.vendite_padiglione WHERE edizione = 2026 AND padiglione = 'TOTALE';
    IF n <> 175 THEN RAISE EXCEPTION 'm2 disponibili 2026 totale: attesi 175, ottenuti %', n; END IF;
    SELECT mq_disponibili INTO n FROM mart.vendite_padiglione WHERE edizione = 2026 AND padiglione = 'P1';
    IF n <> 50 THEN RAISE EXCEPTION 'm2 disponibili P1 2026: attesi 50, ottenuti %', n; END IF;
    UPDATE core.parametro SET valore = 0 WHERE chiave = 'mq_non_vendibili_p2';

    SELECT sum(ricavo_eur) INTO n FROM mart.vendite_padiglione WHERE edizione = 2025 AND padiglione <> 'TOTALE';
    IF n <> (SELECT ricavo_eur FROM mart.vendite_padiglione WHERE edizione = 2025 AND padiglione = 'TOTALE') THEN
        RAISE EXCEPTION 'la somma dei padiglioni 2025 (%) non coincide con la riga TOTALE', n;
    END IF;

    -- ------------------------------------------------------------ rinnovi
    SELECT tornati * 100 + nuovi * 10 + persi INTO n FROM mart.rinnovi_edizione WHERE edizione = 2026;
    IF n <> 112 THEN RAISE EXCEPTION 'rinnovi 2026: attesi 1 tornato, 1 nuovo, 2 persi (112), ottenuto %', n; END IF;

    SELECT tasso_rinnovo_pct INTO n FROM mart.rinnovi_edizione WHERE edizione = 2026;
    IF n <> 33.3 THEN RAISE EXCEPTION 'tasso di rinnovo 2026: atteso 33,3%% (1 su 3), ottenuto %', n; END IF;

    SELECT rinnovi_flag_diversi INTO n FROM mart.rinnovi_edizione WHERE edizione = 2026;
    IF n <> 0 THEN RAISE EXCEPTION 'flag rinnovo di TE1 coerente con il calcolo: attesi 0 diversi, ottenuti %', n; END IF;

    SELECT stato INTO t FROM mart.rinnovi_espositore WHERE edizione = 2026 AND id_espositore = 'TE1';
    IF t IS DISTINCT FROM 'tornato' THEN RAISE EXCEPTION 'TE1 2026: atteso tornato, ottenuto %', t; END IF;

    SELECT padiglione INTO t FROM mart.rinnovi_espositore WHERE edizione = 2026 AND id_espositore = 'TE3';
    IF t IS DISTINCT FROM 'P2' THEN RAISE EXCEPTION 'TE3 perso: padiglione atteso P2 (stand 2025), ottenuto %', t; END IF;

    SELECT tasso_rinnovo_pct INTO n FROM mart.rinnovi_edizione WHERE edizione = 2024;
    IF n IS NOT NULL THEN RAISE EXCEPTION 'tasso di rinnovo 2024: atteso NULL (nessuna edizione precedente), ottenuto %', n; END IF;

    -- ------------------------------------------------------------ pagamenti
    INSERT INTO core.pagamento (id_contratto, tipo, scadenza, pagato_il) VALUES
        ('TC26-1', 'acconto', oggi - 60, oggi - 50),   -- pagato, in ritardo di 10 giorni
        ('TC26-1', 'saldo',   oggi + 10, NULL),        -- da pagare
        ('TC26-4', 'acconto', oggi - 10, NULL),        -- in ritardo
        ('TC26-4', 'saldo',   oggi - 40, NULL);        -- insoluto (oltre 30 giorni)

    SELECT string_agg(id_contratto || ':' || tipo || '=' || stato, ' ' ORDER BY id_contratto, tipo) INTO t
    FROM mart.pagamenti_stato WHERE edizione = 2026;
    IF t <> 'TC26-1:acconto=pagato TC26-1:saldo=da pagare TC26-4:acconto=in ritardo TC26-4:saldo=insoluto' THEN
        RAISE EXCEPTION 'stati dei pagamenti 2026 non attesi: %', t;
    END IF;

    SELECT importo_eur INTO n FROM mart.pagamenti_stato WHERE id_contratto = 'TC26-4' AND tipo = 'saldo';
    IF n <> 6300 THEN RAISE EXCEPTION 'saldo stimato TC26-4: atteso 6.300 (70%% di 9.000), ottenuto %', n; END IF;

    SELECT insoluto_eur * 1000000 + pagati_in_ritardo INTO n FROM mart.incassi_edizione WHERE edizione = 2026;
    IF n <> 6300000001 THEN RAISE EXCEPTION 'incassi 2026: attesi 6.300 insoluti e 1 pagato in ritardo, ottenuto %', n; END IF;

    UPDATE core.parametro SET valore = 60 WHERE chiave = 'giorni_insoluto';
    SELECT stato INTO t FROM mart.pagamenti_stato WHERE id_contratto = 'TC26-4' AND tipo = 'saldo';
    IF t <> 'in ritardo' THEN RAISE EXCEPTION 'con giorni_insoluto = 60 il saldo TC26-4 e'' in ritardo, ottenuto %', t; END IF;
    UPDATE core.parametro SET valore = 30 WHERE chiave = 'giorni_insoluto';

    -- ------------------------------------------------------------ costo per contatto
    INSERT INTO core.visita_stand_oraria (codice_stand, edizione, ora_inizio, scansioni, sorgente) VALUES
        ('TP1A', 2026, timestamptz '2026-12-18 10:00 Europe/Rome', 60, 'test'),
        ('TP1A', 2026, timestamptz '2026-12-18 11:00 Europe/Rome', 40, 'test');
    INSERT INTO core.persona_contatto (email) VALUES ('t1@test.invalid'), ('t2@test.invalid'), ('t3@test.invalid');
    INSERT INTO core.contatto_stand (id, codice_stand, edizione, id_espositore, id_persona, raccolto_il, fascia_eta,
                                     provincia, consenso_marketing, sorgente)
    SELECT 'TL' || k, 'TP1A', 2026, 'TE1', p.id, timestamptz '2026-12-18 10:30 Europe/Rome', f, 'ND', c, 'test'
    FROM (VALUES (1, 't1@test.invalid', '14-17', true), (2, 't2@test.invalid', '25-34', false),
                 (3, 't3@test.invalid', '25-34', true)) AS v(k, email, f, c)
    JOIN core.persona_contatto p ON p.email = v.email;

    SELECT costo_per_contatto INTO n FROM mart.costo_per_contatto_stand WHERE codice_stand = 'TP1A' AND edizione = 2026;
    IF n <> 1466.67 THEN RAISE EXCEPTION 'costo per contatto TP1A (4.400 / 3 raccolti): atteso 1.466,67, ottenuto %', n; END IF;

    SELECT costo_per_contatto INTO n FROM mart.costo_per_contatto_stand WHERE codice_stand = 'TP2B' AND edizione = 2026;
    IF n IS NOT NULL THEN RAISE EXCEPTION 'TP2B senza scanner: costo atteso NULL (A16), ottenuto %', n; END IF;

    SELECT stand_con_scanner * 10 + stand_venduti INTO n FROM mart.costo_per_contatto
    WHERE edizione = 2026 AND padiglione = 'TOTALE';
    IF n <> 12 THEN RAISE EXCEPTION 'stand 2026: attesi 1 con scanner su 2 venduti, ottenuto %', n; END IF;

    UPDATE core.parametro SET valore = 2 WHERE chiave = 'costo_contatto_denominatore';
    SELECT costo_per_contatto INTO n FROM mart.costo_per_contatto WHERE edizione = 2026 AND padiglione = 'TOTALE';
    IF n <> 4400 THEN RAISE EXCEPTION 'denominatore esportabili: atteso 4.400 (1 esportabile: no minore, no senza consenso), ottenuto %', n; END IF;
    UPDATE core.parametro SET valore = 3 WHERE chiave = 'costo_contatto_denominatore';
    SELECT costo_per_contatto INTO n FROM mart.costo_per_contatto WHERE edizione = 2026 AND padiglione = 'TOTALE';
    IF n <> 44 THEN RAISE EXCEPTION 'denominatore visite: atteso 44 (4.400 / 100), ottenuto %', n; END IF;
    UPDATE core.parametro SET valore = 1 WHERE chiave = 'costo_contatto_denominatore';

    SELECT costo_per_contatto INTO n FROM mart.costo_per_contatto WHERE edizione = 2025 AND padiglione = 'TOTALE';
    IF n IS NOT NULL THEN RAISE EXCEPTION 'costo per contatto 2025 senza dati degli stand: atteso NULL, ottenuto %', n; END IF;

    -- ------------------------------------------------------------ biglietti per giorno di acquisto
    INSERT INTO core.biglietto (id, id_ordine, edizione, acquistato_il, canale, tipo_biglietto, giorno_valido, prezzo_eur,
                                persone, fascia_eta, provincia, sorgente) VALUES
        ('TB1', 'OB', 2026, timestamptz '2026-12-10 12:00 Europe/Rome', 'Online', 'TEST', NULL, 20, 1, 'ND', 'ND', 'test'),
        ('TB2', 'OB', 2026, timestamptz '2026-12-11 23:30 Europe/Rome', 'Online', 'TEST', NULL, 20, 1, 'ND', 'ND', 'test'),
        ('TB3', 'OB', 2026, timestamptz '2026-12-18 09:00 Europe/Rome', 'Cassa',  'TEST', NULL, 25, 4, 'ND', 'ND', 'test'),
        ('TB4', 'OB', 2026, timestamptz '2026-12-18 10:00 Europe/Rome', 'Cassa',  'TEST', NULL, 25, 1, 'ND', 'ND', 'test');

    SELECT biglietti * 100 + persone INTO n FROM mart.biglietti_giorno_acquisto
    WHERE edizione = 2026 AND data_acquisto = '2026-12-18' AND canale = 'Cassa';
    IF n <> 205 THEN RAISE EXCEPTION 'primo giorno di fiera, cassa: attesi 2 biglietti e 5 persone, ottenuto %', n; END IF;

    -- 23:30 ora italiana dell'11/12 resta l'11/12 (in UTC sarebbe gia' il 12): 7 giorni all'apertura
    SELECT quota_da_qui_pct INTO n FROM mart.biglietti_anticipo WHERE edizione = 2026 AND giorni_all_apertura = 7;
    IF n <> 75 THEN RAISE EXCEPTION 'biglietti dal settimo giorno in poi: attesi 75%%, ottenuti %', n; END IF;

    SELECT quota_cumulata_pct INTO n FROM mart.biglietti_anticipo WHERE edizione = 2026 AND giorni_all_apertura = 8;
    IF n <> 25 THEN RAISE EXCEPTION 'biglietti con almeno 8 giorni di anticipo: attesi 25%%, ottenuti %', n; END IF;

    SELECT sum(biglietti) INTO n FROM mart.biglietti_giorno_acquisto WHERE edizione = 2026;
    IF n <> (SELECT biglietti_venduti FROM mart.presenze_edizione WHERE edizione = 2026) THEN
        RAISE EXCEPTION 'biglietti per giorno di acquisto (%) diversi dai biglietti venduti di presenze_edizione', n;
    END IF;

    -- ------------------------------------------------------------ pulizia
    DELETE FROM core.biglietto WHERE sorgente = 'test';
    DELETE FROM core.contatto_stand WHERE sorgente = 'test';
    DELETE FROM core.persona_contatto WHERE email LIKE '%@test.invalid';
    DELETE FROM core.visita_stand_oraria WHERE sorgente = 'test';
    DELETE FROM core.contratto WHERE id LIKE 'TC2%';
    DELETE FROM core.espositore WHERE id IN ('TE1', 'TE2', 'TE3', 'TE4');
    DELETE FROM core.stand WHERE codice IN ('TP1A', 'TP1B', 'TP2A', 'TP2B');
    DELETE FROM core.tipo_biglietto WHERE codice = 'TEST';
END $$;
