-- Tornelli -> core.ingresso, una lettura alla volta in ordine di tempo, con la stessa funzione che usera'
-- l'API in tempo reale (core.registra_lettura, V5). Classifica A10-A12 e scrive le anomalie.
-- Richiede core.biglietto gia' caricato (20_biglietto.sql): un codice e' "sconosciuto" se non e' stato venduto.

DELETE FROM core.ingresso WHERE sorgente IN ('tornelli_2024.csv', 'tornelli_2025.csv');

DO $$
DECLARE
    r record;
BEGIN
    FOR r IN
        SELECT l.* FROM n_lettura l
        JOIN core.varco v ON v.codice = l.varco          -- varchi sconosciuti gia' scartati in 02_validate
        ORDER BY l.letto_il, l.sorgente, l.riga
    LOOP
        PERFORM core.registra_lettura(r.edizione, r.codice, r.varco, r.letto_il, r.esito, r.sorgente, r.riga);
    END LOOP;
END $$;

-- A13 Family usato da piu' persone del previsto: piu' presenze valide nello stesso giorno di quante persone copre
INSERT INTO qualita.anomalia (codice, sorgente, chiave, descrizione, azione)
SELECT 'A13', i.sorgente, i.codice_biglietto,
       format('%s ingressi validi il %s con un biglietto per %s persone', count(*), (i.letto_il)::date, b.persone),
       'segnalata'
FROM core.ingresso i
JOIN core.biglietto b ON b.id = i.codice_biglietto
WHERE i.stato = 'valido' AND i.sorgente IN ('tornelli_2024.csv', 'tornelli_2025.csv') AND b.persone > 1
GROUP BY i.sorgente, i.codice_biglietto, (i.letto_il)::date, b.persone
HAVING count(*) > b.persone;

UPDATE qualita.caricamento c
SET righe_accettate = (SELECT count(*) FROM core.ingresso i WHERE i.sorgente = c.sorgente),
    righe_scartate  = c.righe_lette - (SELECT count(*) FROM core.ingresso i WHERE i.sorgente = c.sorgente)
WHERE c.eseguito_il = now() AND c.sorgente IN ('tornelli_2024.csv', 'tornelli_2025.csv');
