-- t003: la regola dei varchi (core.registra_lettura) classifica come previsto. Dati sintetici.
DO $$
DECLARE
    t0 constant timestamptz := '2025-12-19 10:00:00+01';
    s  text;
BEGIN
    INSERT INTO core.provincia VALUES ('ND', 'Non dichiarata') ON CONFLICT DO NOTHING;
    INSERT INTO core.tipo_biglietto VALUES ('TEST') ON CONFLICT DO NOTHING;
    INSERT INTO core.biglietto (id, id_ordine, edizione, acquistato_il, canale, tipo_biglietto, prezzo_eur, persone,
                                fascia_eta, provincia, sorgente)
    VALUES ('TTEST1', 'OTEST', 2025, t0 - interval '10 days', 'Online', 'TEST', 20, 1, 'ND', 'ND', 'test');

    s := core.registra_lettura(2025::smallint, 'TTEST1', 'P1-Nord', t0, true, 'test');
    IF s <> 'valido' THEN RAISE EXCEPTION 'primo passaggio: atteso valido, ottenuto %', s; END IF;

    s := core.registra_lettura(2025::smallint, 'TTEST1', 'P1-Nord', t0 + interval '5 seconds', true, 'test');
    IF s <> 'doppia_lettura' THEN RAISE EXCEPTION 'dopo 5 s: atteso doppia_lettura, ottenuto %', s; END IF;

    s := core.registra_lettura(2025::smallint, 'TTEST1', 'P1-Sud', t0 + interval '60 seconds', false, 'test');
    IF s <> 'antipassback' THEN RAISE EXCEPTION 'respinto dopo ingresso: atteso antipassback, ottenuto %', s; END IF;

    s := core.registra_lettura(2025::smallint, 'TTEST1', 'P1-Nord', t0 + interval '1 day', true, 'test');
    IF s <> 'valido' THEN RAISE EXCEPTION 'giorno dopo: atteso valido, ottenuto %', s; END IF;

    s := core.registra_lettura(2025::smallint, 'TFALSO', 'P1-Nord', t0, false, 'test');
    IF s <> 'codice_sconosciuto' THEN RAISE EXCEPTION 'codice mai venduto: atteso codice_sconosciuto, ottenuto %', s; END IF;

    IF (SELECT count(*) FROM qualita.anomalia WHERE sorgente = 'test') <> 3 THEN
        RAISE EXCEPTION 'attese 3 anomalie registrate (A10, A12, A11)';
    END IF;

    -- pulizia: il test non lascia dati
    DELETE FROM qualita.anomalia WHERE sorgente = 'test';
    DELETE FROM core.ingresso WHERE sorgente = 'test';
    DELETE FROM core.biglietto WHERE sorgente = 'test';
    DELETE FROM core.tipo_biglietto WHERE codice = 'TEST';
END $$;
