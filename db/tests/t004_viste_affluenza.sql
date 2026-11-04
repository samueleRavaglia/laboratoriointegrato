-- t004: le viste di affluenza contano come core.ingresso e tra loro (i numeri devono tornare tra le viste). Dati sintetici.
-- Scenario 2026, giorno 1: tre presenze in P1 tra le 10:00 e le 10:20, una in P2 alle 15:00, una doppia lettura.
DO $$
DECLARE
    g1 constant date := '2026-12-18';
    n  bigint;
BEGIN
    INSERT INTO core.provincia VALUES ('ND', 'Non dichiarata') ON CONFLICT DO NOTHING;
    INSERT INTO core.tipo_biglietto VALUES ('TEST') ON CONFLICT DO NOTHING;
    INSERT INTO core.biglietto (id, id_ordine, edizione, acquistato_il, canale, tipo_biglietto, giorno_valido, prezzo_eur,
                                persone, fascia_eta, provincia, sorgente)
    SELECT 'TV' || k, 'OV', 2026, now(), 'Online', 'TEST', g1, 20, 1, 'ND', 'ND', 'test'
    FROM generate_series(1, 5) AS k;   -- TV5 non entra mai: conversione 4 su 5

    PERFORM core.registra_lettura(2026::smallint, 'TV1', 'P1-Nord', (g1 + time '10:00') AT TIME ZONE 'Europe/Rome', true, 'test');
    PERFORM core.registra_lettura(2026::smallint, 'TV1', 'P1-Nord', (g1 + time '10:00:03') AT TIME ZONE 'Europe/Rome', true, 'test');
    PERFORM core.registra_lettura(2026::smallint, 'TV2', 'P1-Sud',  (g1 + time '10:10') AT TIME ZONE 'Europe/Rome', true, 'test');
    PERFORM core.registra_lettura(2026::smallint, 'TV3', 'P1-Nord', (g1 + time '10:20') AT TIME ZONE 'Europe/Rome', true, 'test');
    PERFORM core.registra_lettura(2026::smallint, 'TV4', 'P2-Ovest', (g1 + time '15:00') AT TIME ZONE 'Europe/Rome', true, 'test');

    SELECT presenze INTO n FROM mart.presenze_edizione WHERE edizione = 2026;
    IF n <> 4 THEN RAISE EXCEPTION 'presenze_edizione: attese 4, ottenute %', n; END IF;

    SELECT sum(ingressi) INTO n FROM mart.ingressi_orari WHERE edizione = 2026;
    IF n <> 4 THEN RAISE EXCEPTION 'ingressi_orari: somma attesa 4 come le presenze, ottenuta %', n; END IF;

    SELECT ingressi INTO n FROM mart.ingressi_orari WHERE edizione = 2026 AND ora = 10 AND varco = 'P1-Nord';
    IF n <> 2 THEN RAISE EXCEPTION 'ingressi_orari P1-Nord ore 10: attesi 2 (la doppia lettura non conta), ottenuti %', n; END IF;

    SELECT conversione_pct INTO n FROM mart.presenze_edizione WHERE edizione = 2026;
    IF n <> 80 THEN RAISE EXCEPTION 'conversione: attesa 80%%, ottenuta %', n; END IF;

    -- con permanenza 240 minuti: alle 10:30 sono dentro i 3 di P1; alle 14:15 l'ingresso delle 10:10 e' uscito
    SELECT presenza_stimata INTO n FROM mart.presenza_stimata
    WHERE edizione = 2026 AND data = g1 AND ora_locale = '10:30' AND padiglione = 'P1';
    IF n <> 3 THEN RAISE EXCEPTION 'presenza stimata P1 10:30: attesa 3, ottenuta %', n; END IF;

    SELECT presenza_stimata INTO n FROM mart.presenza_stimata
    WHERE edizione = 2026 AND data = g1 AND ora_locale = '14:15' AND padiglione = 'TOTALE';
    IF n <> 1 THEN RAISE EXCEPTION 'presenza stimata totale 14:15: attesa 1, ottenuta %', n; END IF;

    SELECT picco INTO n FROM mart.picco_presenza WHERE edizione = 2026 AND data = g1 AND padiglione = 'TOTALE';
    IF n <> 3 THEN RAISE EXCEPTION 'picco totale: atteso 3, ottenuto %', n; END IF;

    DELETE FROM qualita.anomalia WHERE sorgente = 'test';
    DELETE FROM core.ingresso WHERE sorgente = 'test';
    DELETE FROM core.biglietto WHERE sorgente = 'test';
    DELETE FROM core.tipo_biglietto WHERE codice = 'TEST';
END $$;
