-- V5: la regola che decide se una lettura al varco e' una presenza.
-- Scritta una volta sola e usata sia dal caricamento dei file (etl/sql/03_transform) sia dall'API in tempo
-- reale (STF-05, POST /api/varchi/letture): cosi' il cruscotto e i report non possono contare in modo diverso.
--
-- Le letture vanno registrate in ordine di tempo: la classificazione guarda le letture gia' registrate.
--   codice_sconosciuto  il codice non corrisponde a nessun biglietto venduto (A11)
--   antipassback        respinto dopo che lo stesso codice era gia' entrato (A12)
--   respinto            respinto senza un ingresso precedente
--   doppia_lettura      passato di nuovo meno di 10 secondi dopo un passaggio dello stesso codice (A10)
--   valido              tutto il resto: una presenza
-- Con questa regola le presenze tornano con il brief: 45.660 (2024) e 54.599 (2025).

CREATE FUNCTION core.registra_lettura(
    p_edizione  smallint,
    p_codice    text,
    p_varco     text,
    p_letto_il  timestamptz,
    p_esito     boolean,
    p_sorgente  text,
    p_riga      integer DEFAULT NULL
) RETURNS text
LANGUAGE plpgsql AS $$
DECLARE
    v_stato  text;
BEGIN
    IF NOT EXISTS (SELECT 1 FROM core.biglietto WHERE id = p_codice) THEN
        v_stato := 'codice_sconosciuto';
    ELSIF NOT p_esito THEN
        v_stato := CASE WHEN EXISTS (
                SELECT 1 FROM core.ingresso
                WHERE codice_biglietto = p_codice AND esito_varco AND letto_il < p_letto_il)
            THEN 'antipassback' ELSE 'respinto' END;
    ELSIF EXISTS (
            SELECT 1 FROM core.ingresso
            WHERE codice_biglietto = p_codice AND esito_varco
              AND letto_il > p_letto_il - interval '10 seconds' AND letto_il <= p_letto_il) THEN
        v_stato := 'doppia_lettura';
    ELSE
        v_stato := 'valido';
    END IF;

    INSERT INTO core.ingresso (edizione, codice_biglietto, varco, letto_il, esito_varco, stato, sorgente, riga_sorgente)
    VALUES (p_edizione, p_codice, p_varco, p_letto_il, p_esito, v_stato, p_sorgente, p_riga);

    IF v_stato IN ('doppia_lettura', 'codice_sconosciuto', 'antipassback') THEN
        INSERT INTO qualita.anomalia (codice, sorgente, riga_sorgente, chiave, descrizione, azione)
        VALUES (
            CASE v_stato WHEN 'doppia_lettura' THEN 'A10' WHEN 'codice_sconosciuto' THEN 'A11' ELSE 'A12' END,
            p_sorgente, p_riga, p_codice,
            CASE v_stato
                WHEN 'doppia_lettura'     THEN 'Stesso codice letto meno di 10 secondi dopo: non e'' una nuova presenza'
                WHEN 'codice_sconosciuto' THEN 'Codice mai venduto: tentativo con biglietto falso o di test'
                ELSE 'Respinto dopo un ingresso gia'' riuscito: biglietto passato ad altri'
            END,
            'scartata');
    END IF;

    RETURN v_stato;
END $$;

COMMENT ON FUNCTION core.registra_lettura IS
    'Classifica e registra una lettura al varco (A10-A12). Unica implementazione, usata da ETL e API';
