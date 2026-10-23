-- t001: gli schemi dell'architettura (D2) esistono e il registro anomalie ha le colonne previste.
-- Ogni test in db/tests fallisce con RAISE EXCEPTION. check-db.sh lo esegue su un database appena migrato.
DO $$
DECLARE
    mancanti text;
BEGIN
    SELECT string_agg(s, ', ') INTO mancanti
    FROM unnest(ARRAY['staging', 'core', 'mart', 'qualita']) AS s
    WHERE NOT EXISTS (SELECT 1 FROM information_schema.schemata WHERE schema_name = s);
    IF mancanti IS NOT NULL THEN
        RAISE EXCEPTION 'Schemi mancanti: %', mancanti;
    END IF;

    SELECT string_agg(c, ', ') INTO mancanti
    FROM unnest(ARRAY['codice', 'sorgente', 'riga_sorgente', 'chiave', 'descrizione', 'azione', 'rilevata_il']) AS c
    WHERE NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'qualita' AND table_name = 'anomalia' AND column_name = c);
    IF mancanti IS NOT NULL THEN
        RAISE EXCEPTION 'qualita.anomalia: colonne mancanti: %', mancanti;
    END IF;
END $$;
