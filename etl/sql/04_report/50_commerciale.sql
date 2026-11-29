-- Riconciliazione commerciale con i numeri del brief, letta dalle viste mart (DIR-04): se torna qui, torna in
-- Power BI. Valori attesi in db/views/R__40_riconciliazione.sql, controllo bloccante in etl/sql/05_controllo (F-15).
-- Con mq_non_vendibili_p2 diverso da 0 (core.parametro) saturazione e ricavo per m2 disponibile cambiano di
-- proposito: allora vanno aggiornati i valori attesi, con il motivo.
\echo
\echo 'Riconciliazione commerciale, rinnovi 2024 -> 2025 e pagamenti storici senza data (atteso = brief e analisi; reale = viste mart)'
SELECT area, edizione, indicatore, atteso, reale, esito
FROM qualita.riconciliazione
WHERE area IN ('commerciale', 'rinnovi', 'pagamenti')
ORDER BY CASE area WHEN 'commerciale' THEN 1 WHEN 'rinnovi' THEN 2 ELSE 3 END, ordine, edizione;
