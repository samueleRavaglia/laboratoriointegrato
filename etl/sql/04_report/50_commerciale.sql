-- Riconciliazione commerciale con i numeri del brief (docs/analisi-dati.md, par. 2 e controlli superati).
-- Ricavi = somma dell'imponibile (dopo sconto, IVA esclusa). Rinnovi: chi torna l'anno dopo, confrontato con il flag del file.
\echo
\echo 'Riconciliazione commerciale (atteso = profilazione dei dati, confermata dal brief)'
WITH atteso(edizione, espositori, ricavi) AS (VALUES (2024, 88, 706310.35), (2025, 110, 821730.60)),
reale AS (
    SELECT edizione, count(DISTINCT id_espositore) AS espositori, sum(imponibile_eur) AS ricavi
    FROM core.contratto WHERE origine = 'storico' GROUP BY edizione
)
SELECT a.edizione, r.espositori, a.espositori AS espositori_attesi, r.ricavi, a.ricavi AS ricavi_attesi,
       CASE WHEN r.espositori = a.espositori AND r.ricavi = a.ricavi THEN 'ok' ELSE 'DIVERSO' END AS esito
FROM atteso a LEFT JOIN reale r USING (edizione)
ORDER BY a.edizione;

\echo
\echo 'Espositori 2024 -> 2025 (atteso: 70 tornati, 18 persi, 40 nuovi; flag rinnovo coerente)'
WITH e24 AS (SELECT DISTINCT id_espositore FROM core.contratto WHERE edizione = 2024),
     c25 AS (SELECT id_espositore, rinnovo FROM core.contratto WHERE edizione = 2025)
SELECT (SELECT count(*) FROM c25 WHERE id_espositore IN (SELECT id_espositore FROM e24))       AS tornati,
       (SELECT count(*) FROM e24 WHERE id_espositore NOT IN (SELECT id_espositore FROM c25))   AS persi,
       (SELECT count(*) FROM c25 WHERE id_espositore NOT IN (SELECT id_espositore FROM e24))   AS nuovi,
       (SELECT count(*) FROM c25 WHERE rinnovo <> (id_espositore IN (SELECT id_espositore FROM e24))) AS flag_rinnovo_diversi;
