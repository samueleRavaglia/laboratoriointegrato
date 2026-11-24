-- t010: seconda barriera dell'area espositori (POR-08, R__92_portale.sql). Dati sintetici, edizione 2026, 18/12.
-- Scenario: cinque stand in P2 (TR1-TR5) di cinque espositori (TRA1-TRA5), alle 10:00 con 10, 20, 30, 40, 50 visite:
-- media del padiglione = 30 su 5 stand. A = TRA1, B = TRA2.
DO $$
DECLARE
    g1 constant date := '2026-12-18';
BEGIN
    INSERT INTO core.espositore (id, ragione_sociale) SELECT 'TRA' || k, 'Isolamento ' || k FROM generate_series(1, 5) AS k;
    INSERT INTO core.stand (codice, padiglione, mq, posizione, attivo_dal)
    SELECT 'TR' || k, 'P2', 16, 'linea', 2026 FROM generate_series(1, 5) AS k;
    INSERT INTO core.contratto (id, edizione, id_espositore, codice_stand, data_firma, imponibile_listino_eur,
                                sconto_pct, imponibile_eur, rinnovo, origine)
    SELECT 'TRK' || k, 2026, 'TRA' || k, 'TR' || k, '2026-06-01', 3000, 0, 3000, false, 'power_apps'
    FROM generate_series(1, 5) AS k;
    INSERT INTO core.visita_stand_oraria (codice_stand, edizione, ora_inizio, scansioni, sorgente)
    SELECT 'TR' || k, 2026, (g1 + time '10:00') AT TIME ZONE 'Europe/Rome', 10 * k, 't010' FROM generate_series(1, 5) AS k;
END $$;

-- 1. Con A in sessione escono solo le righe di A, e la media del padiglione e' quella calcolata su tutti (mart)
DO $$
DECLARE
    altri  bigint;
    mie    bigint;
    media  numeric;
BEGIN
    PERFORM set_config('arcade.espositore', 'TRA1', true);
    SELECT count(*) FILTER (WHERE id_espositore <> 'TRA1'), count(*) FILTER (WHERE id_espositore = 'TRA1')
    INTO altri, mie FROM portale.visite_stand_oraria();
    IF altri <> 0 OR mie = 0 THEN
        RAISE EXCEPTION 'visite_stand_oraria con TRA1 in sessione: % righe di altri, % sue', altri, mie;
    END IF;
    IF EXISTS (SELECT 1 FROM portale.confronto_padiglione_stand() WHERE id_espositore <> 'TRA1')
       OR EXISTS (SELECT 1 FROM portale.contatti_stand() WHERE id_espositore <> 'TRA1')
       OR EXISTS (SELECT 1 FROM portale.contatti_stand_profilo() WHERE id_espositore <> 'TRA1') THEN
        RAISE EXCEPTION 'una funzione portale restituisce righe di un altro espositore';
    END IF;
    SELECT media_padiglione INTO media FROM portale.confronto_padiglione_stand()
    WHERE codice_stand = 'TR1' AND ora = 10 AND data = '2026-12-18';
    IF media IS DISTINCT FROM 30 THEN
        RAISE EXCEPTION 'media del padiglione vista da TRA1: attesa 30 (tutti gli stand), ottenuta %', media;
    END IF;
END $$;

-- 2. A chiede esplicitamente i dati di B: nessuna riga. Senza espositore in sessione: nessuna riga.
DO $$
BEGIN
    PERFORM set_config('arcade.espositore', 'TRA1', true);
    IF EXISTS (SELECT 1 FROM portale.visite_stand_oraria() WHERE id_espositore = 'TRA2' OR codice_stand = 'TR2') THEN
        RAISE EXCEPTION 'TRA1 vede le visite di TRA2';
    END IF;
    PERFORM set_config('arcade.espositore', '', true);
    IF EXISTS (SELECT 1 FROM portale.visite_stand_oraria()) OR EXISTS (SELECT 1 FROM portale.contatti_stand()) THEN
        RAISE EXCEPTION 'senza espositore in sessione le funzioni portale restituiscono righe';
    END IF;
END $$;

-- 3. Con il ruolo del portale: le funzioni funzionano, mart e core sono chiusi (una query "dimenticata" fallisce)
SET ROLE arcade_portale;
DO $$
BEGIN
    PERFORM set_config('arcade.espositore', 'TRA2', true);
    IF (SELECT count(*) FROM portale.visite_stand_oraria() WHERE codice_stand = 'TR2') = 0 THEN
        RAISE EXCEPTION 'arcade_portale non legge le proprie righe dalle funzioni portale';
    END IF;
    BEGIN
        PERFORM 1 FROM mart.visite_stand_oraria LIMIT 1;
        RAISE EXCEPTION 'arcade_portale ha letto mart.visite_stand_oraria senza filtro';
    EXCEPTION WHEN insufficient_privilege THEN NULL;
    END;
    BEGIN
        PERFORM 1 FROM core.contratto LIMIT 1;
        RAISE EXCEPTION 'arcade_portale ha letto core.contratto';
    EXCEPTION WHEN insufficient_privilege THEN NULL;
    END;
END $$;
RESET ROLE;

-- pulizia: il test non lascia dati
DO $$
BEGIN
    DELETE FROM core.visita_stand_oraria WHERE sorgente = 't010';
    DELETE FROM core.contratto WHERE id LIKE 'TRK%';
    DELETE FROM core.stand WHERE codice LIKE 'TR_';
    DELETE FROM core.espositore WHERE id LIKE 'TRA%';
END $$;
