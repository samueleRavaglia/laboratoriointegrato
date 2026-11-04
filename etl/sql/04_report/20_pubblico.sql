-- Anomalie trovate in questo caricamento e riconciliazione con i numeri del brief (docs/analisi-dati.md, par. 2).
-- Non sostituisce i test di riconciliazione (F-15): li rende visibili a ogni caricamento.
\echo
\echo 'Anomalie per codice'
SELECT codice, azione, count(*) AS righe
FROM qualita.anomalia
WHERE rilevata_il = now()
GROUP BY codice, azione
ORDER BY codice, azione;

\echo
\echo 'Riconciliazione pubblico (atteso = profilazione dei dati, confermata dal brief)'
WITH atteso(edizione, biglietti, presenze) AS (VALUES (2024, 35719, 45660), (2025, 42556, 54599))
SELECT a.edizione,
       (SELECT count(*) FROM core.biglietto b WHERE b.edizione = a.edizione)                         AS biglietti,
       a.biglietti                                                                                   AS biglietti_attesi,
       (SELECT count(*) FROM core.ingresso i WHERE i.edizione = a.edizione AND i.stato = 'valido')  AS presenze,
       a.presenze                                                                                    AS presenze_attese,
       CASE WHEN (SELECT count(*) FROM core.biglietto b WHERE b.edizione = a.edizione) = a.biglietti
             AND (SELECT count(*) FROM core.ingresso i WHERE i.edizione = a.edizione AND i.stato = 'valido') = a.presenze
            THEN 'ok' ELSE 'DIVERSO' END                                                             AS esito
FROM atteso a
ORDER BY a.edizione;
