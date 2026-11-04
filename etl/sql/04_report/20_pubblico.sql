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
\echo 'Riconciliazione pubblico (atteso = profilazione dei dati, confermata dal brief; letto dalla vista mart)'
WITH atteso(edizione, biglietti, presenze) AS (VALUES (2024, 35719, 45660), (2025, 42556, 54599))
SELECT a.edizione,
       p.biglietti_venduti                                                          AS biglietti,
       a.biglietti                                                                  AS biglietti_attesi,
       p.presenze,
       a.presenze                                                                   AS presenze_attese,
       p.conversione_pct,
       CASE WHEN p.biglietti_venduti = a.biglietti AND p.presenze = a.presenze
            THEN 'ok' ELSE 'DIVERSO' END                                            AS esito
FROM atteso a
JOIN mart.presenze_edizione p ON p.edizione = a.edizione
ORDER BY a.edizione;
