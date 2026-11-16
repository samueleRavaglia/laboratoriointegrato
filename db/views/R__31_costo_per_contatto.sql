-- Costo per contatto (DIR-04). Domanda: quanto paga un espositore per ogni contatto raccolto con lo stand?
--   costo per contatto dello stand = imponibile del contratto / denominatore dello stesso stand
--   denominatore da core.parametro.costo_contatto_denominatore: 1 = contatti raccolti, 2 = esportabili, 3 = visite
--   esportabili = consenso marketing si' e fascia non di minori (A18, A19)
-- Solo stand con scanner (A16): uno stand senza scansioni ne' contatti ha NULL, non zero. Edizioni senza dati
-- degli stand (2024) hanno NULL. Il numeratore e' quanto paga l'espositore, non il costo della fiera.
-- Il denominatore usato e' sempre in colonna: con le visite il valore e' circa un ventesimo, va detto accanto al numero.
-- Le viste leggono core.visita_stand_oraria e core.contatto_stand, popolate dalle trasformazioni degli stand (F-12).

DROP VIEW IF EXISTS mart.costo_per_contatto_stand CASCADE;
CREATE VIEW mart.costo_per_contatto_stand AS
WITH par AS (
    SELECT coalesce(max(valore) FILTER (WHERE chiave = 'costo_contatto_denominatore'), 1)::int AS denominatore
    FROM core.parametro
),
visite AS (
    SELECT edizione, codice_stand, sum(scansioni) AS visite
    FROM core.visita_stand_oraria
    GROUP BY edizione, codice_stand
),
contatti AS (
    SELECT k.edizione, k.codice_stand,
           count(*)                                                    AS contatti_raccolti,
           count(*) FILTER (WHERE k.consenso_marketing AND NOT f.minore) AS contatti_esportabili
    FROM core.contatto_stand k
    JOIN core.fascia_eta f ON f.codice = k.fascia_eta
    GROUP BY k.edizione, k.codice_stand
),
stand AS (
    SELECT c.edizione, c.codice_stand, s.padiglione, c.id_espositore, c.imponibile_eur AS ricavo_eur,
           (v.codice_stand IS NOT NULL OR k.codice_stand IS NOT NULL) AS con_scanner,
           v.visite, k.contatti_raccolti, k.contatti_esportabili
    FROM core.contratto c
    JOIN core.stand s ON s.codice = c.codice_stand
    LEFT JOIN visite v   ON v.edizione = c.edizione AND v.codice_stand = c.codice_stand
    LEFT JOIN contatti k ON k.edizione = c.edizione AND k.codice_stand = c.codice_stand
)
SELECT s.edizione,
       s.codice_stand,
       s.padiglione,
       s.id_espositore,
       s.ricavo_eur,
       s.con_scanner,
       CASE WHEN s.con_scanner THEN coalesce(s.contatti_raccolti, 0) END     AS contatti_raccolti,
       CASE WHEN s.con_scanner THEN coalesce(s.contatti_esportabili, 0) END  AS contatti_esportabili,
       CASE WHEN s.con_scanner THEN coalesce(s.visite, 0) END                AS visite,
       CASE par.denominatore WHEN 1 THEN 'contatti raccolti' WHEN 2 THEN 'contatti esportabili'
                             WHEN 3 THEN 'visite' END                         AS denominatore,
       CASE WHEN s.con_scanner THEN
           round(s.ricavo_eur / nullif(CASE par.denominatore
                                           WHEN 1 THEN coalesce(s.contatti_raccolti, 0)
                                           WHEN 2 THEN coalesce(s.contatti_esportabili, 0)
                                           WHEN 3 THEN coalesce(s.visite, 0) END, 0), 2) END AS costo_per_contatto
FROM stand s CROSS JOIN par;
COMMENT ON VIEW mart.costo_per_contatto_stand IS
    'Costo per contatto per contratto e stand. NULL senza scanner (A16) o senza contatti. '
    'Denominatore da core.parametro.costo_contatto_denominatore, riportato in colonna. Vista per la direzione, non per il portale';

DROP VIEW IF EXISTS mart.costo_per_contatto CASCADE;
CREATE VIEW mart.costo_per_contatto AS
WITH agg AS (
    SELECT edizione, coalesce(padiglione, 'TOTALE') AS padiglione,
           count(*)                                                AS stand_venduti,
           count(*) FILTER (WHERE con_scanner)                     AS stand_con_scanner,
           sum(ricavo_eur) FILTER (WHERE con_scanner)              AS ricavo_stand_con_scanner_eur,
           sum(contatti_raccolti)                                  AS contatti_raccolti,
           sum(contatti_esportabili)                               AS contatti_esportabili,
           sum(visite)                                             AS visite,
           max(denominatore)                                       AS denominatore,
           percentile_cont(0.5) WITHIN GROUP (ORDER BY costo_per_contatto) AS costo_mediano_stand
    FROM mart.costo_per_contatto_stand
    GROUP BY GROUPING SETS ((edizione, padiglione), (edizione))
)
SELECT a.edizione,
       a.padiglione,
       a.stand_venduti,
       a.stand_con_scanner,
       a.ricavo_stand_con_scanner_eur,
       a.contatti_raccolti,
       a.contatti_esportabili,
       a.visite,
       a.denominatore,
       round(a.ricavo_stand_con_scanner_eur
             / nullif(CASE a.denominatore WHEN 'contatti raccolti'    THEN a.contatti_raccolti
                                          WHEN 'contatti esportabili' THEN a.contatti_esportabili
                                          WHEN 'visite'               THEN a.visite END, 0), 2) AS costo_per_contatto,
       round(a.costo_mediano_stand::numeric, 2)                                                AS costo_mediano_stand
FROM agg a;
COMMENT ON VIEW mart.costo_per_contatto IS
    'Costo per contatto per edizione e padiglione, con TOTALE: ricavi degli stand con scanner / loro denominatore. '
    '2025, contatti raccolti: 390,9 EUR aggregato, 363,4 EUR mediana per stand. 2024: NULL (nessun dato degli stand)';
