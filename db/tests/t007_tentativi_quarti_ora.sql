-- t007: tentativi non validi e ingressi per quarto d'ora (STF-04, per il cruscotto STF-06). Dati sintetici, 2026.
-- Scenario, 18/12/2026:
--   10:05:00 TQ1 P1-Nord passa                 -> valido
--   10:05:04 TQ1 P1-Nord passa di nuovo         -> doppia lettura (non e' un tentativo)
--   10:07:00 MAI P2-Ovest respinto              -> codice sconosciuto
--   10:12:00 TQ2 P1-Nord passa                 -> valido
--   10:20:00 TQ1 P1-Sud  respinto               -> antipassback
--   10:31:00 TQ3 P3-Est  respinto               -> respinto (mai entrato)
DO $$
DECLARE
    g1 constant date := '2026-12-18';
    n  bigint;
BEGIN
    INSERT INTO core.provincia VALUES ('ND', 'Non dichiarata') ON CONFLICT DO NOTHING;
    INSERT INTO core.tipo_biglietto VALUES ('TEST') ON CONFLICT DO NOTHING;
    INSERT INTO core.biglietto (id, id_ordine, edizione, acquistato_il, canale, tipo_biglietto, giorno_valido, prezzo_eur,
                                persone, fascia_eta, provincia, sorgente)
    SELECT 'TQ' || k, 'OQ', 2026, now(), 'Online', 'TEST', g1, 20, 1, 'ND', 'ND', 'test'
    FROM generate_series(1, 3) AS k;

    PERFORM core.registra_lettura(2026::smallint, 'TQ1', 'P1-Nord',  (g1 + time '10:05:00') AT TIME ZONE 'Europe/Rome', true,  'test');
    PERFORM core.registra_lettura(2026::smallint, 'TQ1', 'P1-Nord',  (g1 + time '10:05:04') AT TIME ZONE 'Europe/Rome', true,  'test');
    PERFORM core.registra_lettura(2026::smallint, 'MAI', 'P2-Ovest', (g1 + time '10:07:00') AT TIME ZONE 'Europe/Rome', false, 'test');
    PERFORM core.registra_lettura(2026::smallint, 'TQ2', 'P1-Nord',  (g1 + time '10:12:00') AT TIME ZONE 'Europe/Rome', true,  'test');
    PERFORM core.registra_lettura(2026::smallint, 'TQ1', 'P1-Sud',   (g1 + time '10:20:00') AT TIME ZONE 'Europe/Rome', false, 'test');
    PERFORM core.registra_lettura(2026::smallint, 'TQ3', 'P3-Est',   (g1 + time '10:31:00') AT TIME ZONE 'Europe/Rome', false, 'test');

    -- tentativi: uno per tipo, la doppia lettura non c'e'
    SELECT sum(tentativi) INTO n FROM mart.tentativi_non_validi WHERE edizione = 2026;
    IF n <> 3 THEN RAISE EXCEPTION 'tentativi non validi 2026: attesi 3 (doppia lettura esclusa), ottenuti %', n; END IF;
    SELECT tentativi INTO n FROM mart.tentativi_non_validi WHERE edizione = 2026 AND tipo = 'antipassback' AND varco = 'P1-Sud' AND ora = 10;
    IF n IS DISTINCT FROM 1 THEN RAISE EXCEPTION 'antipassback P1-Sud ore 10: atteso 1, ottenuto %', n; END IF;
    SELECT count(DISTINCT tipo) INTO n FROM mart.tentativi_non_validi WHERE edizione = 2026;
    IF n <> 3 THEN RAISE EXCEPTION 'tipi di tentativo 2026: attesi codice_sconosciuto, antipassback, respinto; ottenuti %', n; END IF;

    -- quarti d'ora: P1-Nord 10:00-10:15 = 2 ingressi; 10:15 = 0 ma il cumulato resta 2
    SELECT ingressi INTO n FROM mart.ingressi_quarto_ora WHERE data = g1 AND varco = 'P1-Nord' AND ora_locale = '10:00';
    IF n <> 2 THEN RAISE EXCEPTION 'P1-Nord 10:00-10:15: attesi 2 ingressi, ottenuti %', n; END IF;
    SELECT ingressi * 100 + ingressi_cumulati INTO n FROM mart.ingressi_quarto_ora
    WHERE data = g1 AND varco = 'P1-Nord' AND ora_locale = '10:15';
    IF n <> 2 THEN RAISE EXCEPTION 'P1-Nord 10:15: attesi 0 ingressi e 2 cumulati, ottenuto %', n; END IF;

    -- ogni fascia esiste anche vuota: 40 quarti d'ora (9-19) per 4 varchi per 3 giorni
    SELECT count(*) INTO n FROM mart.ingressi_quarto_ora WHERE edizione = 2026;
    IF n <> 480 THEN RAISE EXCEPTION 'fasce 2026: attese 480, ottenute %', n; END IF;

    -- i quarti d'ora tornano con le presenze
    SELECT sum(ingressi) INTO n FROM mart.ingressi_quarto_ora WHERE edizione = 2026;
    IF n <> (SELECT presenze FROM mart.presenze_edizione WHERE edizione = 2026) THEN
        RAISE EXCEPTION 'somma dei quarti d''ora (%) diversa dalle presenze 2026', n;
    END IF;

    DELETE FROM qualita.anomalia WHERE sorgente = 'test';
    DELETE FROM core.ingresso WHERE sorgente = 'test';
    DELETE FROM core.biglietto WHERE sorgente = 'test';
    DELETE FROM core.tipo_biglietto WHERE codice = 'TEST';
END $$;
