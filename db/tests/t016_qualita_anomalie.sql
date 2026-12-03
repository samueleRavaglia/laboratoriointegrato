-- t016: anomalie contate per codice (STF-09). Dati sintetici.
DO $$
DECLARE
    r record;
BEGIN
    INSERT INTO qualita.anomalia (codice, sorgente, riga_sorgente, chiave, descrizione, azione)
    VALUES ('A10', 'prova_2025.csv', 1, 'TQ1', 'testo della riga con ESP999', 'scartata'),
           ('A10', 'prova_2025.csv', 2, 'TQ2', 'testo della riga', 'scartata'),
           ('A99', 'prova_senza_anno', 3, 'TQ3', 'testo della riga', 'segnalata');

    SELECT * INTO STRICT r FROM mart.qualita_anomalie WHERE sorgente = 'prova_2025.csv';
    IF r.edizione <> 2025 OR r.codice <> 'A10' OR r.righe <> 2 OR r.azione <> 'scartata'
       OR r.descrizione <> 'Doppia lettura dello stesso codice entro 10 secondi' THEN
        RAISE EXCEPTION 'conteggio per codice errato: %', r;
    END IF;

    SELECT * INTO STRICT r FROM mart.qualita_anomalie WHERE sorgente = 'prova_senza_anno';
    IF r.edizione IS NOT NULL OR r.descrizione <> 'Anomalia non ancora descritta' THEN
        RAISE EXCEPTION 'codice fuori catalogo o edizione errati: %', r;
    END IF;

    -- la vista non deve portare fuori i dati della singola riga
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_schema = 'mart' AND table_name = 'qualita_anomalie'
                 AND column_name IN ('chiave', 'riga_sorgente')) THEN
        RAISE EXCEPTION 'mart.qualita_anomalie espone colonne di riga';
    END IF;
    IF NOT has_table_privilege('arcade_mart_lettura', 'mart.qualita_anomalie', 'SELECT')
       OR has_schema_privilege('arcade_mart_lettura', 'qualita', 'USAGE') THEN
        RAISE EXCEPTION 'permessi errati: l''API deve leggere la vista mart e non lo schema qualita';
    END IF;

    DELETE FROM qualita.anomalia WHERE sorgente LIKE 'prova%';
END $$;
