-- Riconciliazione degli stand con l'analisi (A14-A21), letta dalle viste mart che usano portale e cruscotto.
-- Valori attesi in db/views/R__40_riconciliazione.sql, controllo bloccante in etl/sql/05_controllo (F-15).
\echo
\echo 'Riconciliazione stand (atteso = analisi dei dati; reale = viste mart)'
SELECT edizione, indicatore, atteso, reale, esito
FROM qualita.riconciliazione
WHERE area = 'stand'
ORDER BY ordine, edizione;
