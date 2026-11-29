-- Anomalie trovate in questo caricamento e riconciliazione del pubblico con i numeri del brief.
-- I valori attesi sono in db/views/R__40_riconciliazione.sql: qui si mostrano, il controllo bloccante e'
-- in etl/sql/05_controllo (F-15).
\echo
\echo 'Anomalie per codice'
SELECT codice, azione, count(*) AS righe
FROM qualita.anomalia
WHERE rilevata_il = now()
GROUP BY codice, azione
ORDER BY codice, azione;

\echo
\echo 'Riconciliazione pubblico (atteso = brief e analisi dei dati; reale = viste mart)'
SELECT edizione, indicatore, atteso, reale, esito
FROM qualita.riconciliazione
WHERE area = 'pubblico'
ORDER BY ordine, edizione;
