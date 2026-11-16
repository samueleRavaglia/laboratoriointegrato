-- KPI commerciali di base (DIR-04): espositori e ricavi, saturazione, ricavo per m2 e per padiglione, rinnovi.
-- Definizioni in docs/kpi/kpi-dictionary.md, "Schede: commerciale". Power BI, API e portale leggono queste viste.
--   ricavo = core.contratto.imponibile_eur (dopo sconto, IVA esclusa: area, maggiorazioni, extra, sponsorizzazioni)
--   stand disponibile nell'edizione E = core.stand.attivo_dal <= E; il padiglione e' quello dello stand
--   contano tutti i contratti di core: storici dal file e, dal 2026, quelli firmati arrivati dall'API
-- Ogni edizione di core.edizione ha le sue righe, anche il 2026 in vendita: stato_dati dice se e' chiusa.
-- Le viste che dipendono da altre stanno nello stesso file: Flyway rilancia solo il file modificato
-- e DROP VIEW ... CASCADE cancellerebbe le dipendenti senza ricrearle.

DROP VIEW IF EXISTS mart.vendite_padiglione CASCADE;
CREATE VIEW mart.vendite_padiglione AS
WITH par AS (
    SELECT coalesce(max(valore) FILTER (WHERE chiave = 'mq_non_vendibili_p2'), 0) AS mq_non_vendibili_p2
    FROM core.parametro
),
disponibili AS (
    SELECT e.anno AS edizione, coalesce(s.padiglione, 'TOTALE') AS padiglione,
           count(*) AS stand_disponibili,
           sum(s.mq) AS mq_planimetria
    FROM core.edizione e
    JOIN core.stand s ON s.attivo_dal <= e.anno
    GROUP BY GROUPING SETS ((e.anno, s.padiglione), (e.anno))
),
venduti AS (
    SELECT c.edizione, coalesce(s.padiglione, 'TOTALE') AS padiglione,
           count(*)                        AS stand_venduti,
           count(DISTINCT c.id_espositore) AS espositori,
           sum(s.mq)                       AS mq_venduti,
           sum(c.imponibile_eur)           AS ricavo_eur
    FROM core.contratto c
    JOIN core.stand s ON s.codice = c.codice_stand
    GROUP BY GROUPING SETS ((c.edizione, s.padiglione), (c.edizione))
),
base AS (
    SELECT d.edizione, d.padiglione, d.stand_disponibili,
           coalesce(v.stand_venduti, 0) AS stand_venduti,
           coalesce(v.espositori, 0)    AS espositori,
           CASE WHEN d.padiglione IN ('P2', 'TOTALE') THEN par.mq_non_vendibili_p2 ELSE 0 END AS mq_non_vendibili,
           d.mq_planimetria,
           coalesce(v.mq_venduti, 0)    AS mq_venduti,
           coalesce(v.ricavo_eur, 0)    AS ricavo_eur
    FROM disponibili d
    CROSS JOIN par
    LEFT JOIN venduti v USING (edizione, padiglione)
)
SELECT b.edizione,
       b.padiglione,
       CASE WHEN e.data_fine < current_date THEN 'completa' ELSE 'in corso' END            AS stato_dati,
       b.stand_disponibili,
       b.stand_venduti,
       round(100.0 * b.stand_venduti / nullif(b.stand_disponibili, 0), 1)                  AS saturazione_stand_pct,
       b.mq_planimetria,
       b.mq_non_vendibili,
       b.mq_planimetria - b.mq_non_vendibili                                               AS mq_disponibili,
       b.mq_venduti,
       round(100.0 * b.mq_venduti / nullif(b.mq_planimetria - b.mq_non_vendibili, 0), 1)   AS saturazione_mq_pct,
       b.espositori,
       b.ricavo_eur,
       round(100.0 * b.ricavo_eur
             / nullif(sum(b.ricavo_eur) FILTER (WHERE b.padiglione = 'TOTALE') OVER (PARTITION BY b.edizione), 0), 1)
                                                                                           AS quota_ricavo_pct,
       round(b.ricavo_eur / nullif(b.mq_venduti, 0), 2)                                    AS ricavo_per_mq_venduto,
       round(b.ricavo_eur / nullif(b.mq_planimetria - b.mq_non_vendibili, 0), 2)           AS ricavo_per_mq_disponibile
FROM base b
JOIN core.edizione e ON e.anno = b.edizione;
COMMENT ON VIEW mart.vendite_padiglione IS
    'Espositori, ricavi, saturazione e ricavo per m2 per edizione e padiglione, con riga TOTALE. '
    '2024: 88 espositori, 706.310,35 EUR, saturazione 66,1% (m2); 2025: 110, 821.730,60 EUR, 70,8%. '
    'mq_non_vendibili da core.parametro.mq_non_vendibili_p2 (A04)';
COMMENT ON COLUMN mart.vendite_padiglione.ricavo_per_mq_venduto IS 'Quanto rende lo stand venduto: ricavi / m2 venduti';
COMMENT ON COLUMN mart.vendite_padiglione.ricavo_per_mq_disponibile IS
    'Quanto rende il padiglione, invenduto compreso: ricavi / m2 disponibili. Va letto insieme a ricavo_per_mq_venduto';


-- Rinnovi: per l'edizione E, rispetto all'edizione precedente in core.edizione (E - 1 per le nostre edizioni).
--   tornato = contratto in E e nella precedente; nuovo = solo in E; perso = solo nella precedente.
--   Finche' E non e' iniziata, chi manca puo' ancora firmare: "perso da confermare".
-- Conta l'espositore, non lo stand: chi torna con un altro stand e' tornato. Nessun dato personale (referente, email).
DROP VIEW IF EXISTS mart.rinnovi_espositore CASCADE;
CREATE VIEW mart.rinnovi_espositore AS
WITH partecipazione AS (
    SELECT c.edizione, c.id_espositore,
           min(c.codice_stand)   AS codice_stand,
           sum(c.imponibile_eur) AS ricavo_eur,
           bool_or(c.rinnovo)    AS rinnovo_dichiarato
    FROM core.contratto c
    GROUP BY c.edizione, c.id_espositore
),
edizioni AS (
    SELECT e.anno AS edizione, e.data_inizio, e.data_fine,
           (SELECT max(p.anno) FROM core.edizione p WHERE p.anno < e.anno) AS precedente
    FROM core.edizione e
),
universo AS (
    SELECT DISTINCT k.edizione, k.precedente, k.data_inizio, k.data_fine, p.id_espositore
    FROM edizioni k
    JOIN partecipazione p ON p.edizione = k.edizione OR p.edizione = k.precedente
)
SELECT u.edizione,
       u.precedente                                                         AS edizione_precedente,
       u.id_espositore,
       x.ragione_sociale,
       x.settore,
       CASE WHEN u.precedente IS NULL                       THEN NULL       -- 2024: nessuna edizione precedente
            WHEN a.id_espositore IS NOT NULL AND p.id_espositore IS NOT NULL THEN 'tornato'
            WHEN a.id_espositore IS NOT NULL                THEN 'nuovo'
            WHEN u.data_inizio > current_date               THEN 'perso da confermare'
            ELSE 'perso' END                                                AS stato,
       a.codice_stand,
       p.codice_stand                                                       AS codice_stand_precedente,
       coalesce(sa.padiglione, sp.padiglione)                               AS padiglione,
       a.ricavo_eur,
       p.ricavo_eur                                                         AS ricavo_precedente_eur,
       a.rinnovo_dichiarato,
       CASE WHEN u.data_fine < current_date THEN 'completa' ELSE 'in corso' END AS stato_dati
FROM universo u
JOIN core.espositore x ON x.id = u.id_espositore
LEFT JOIN partecipazione a ON a.edizione = u.edizione   AND a.id_espositore = u.id_espositore
LEFT JOIN partecipazione p ON p.edizione = u.precedente AND p.id_espositore = u.id_espositore
LEFT JOIN core.stand sa ON sa.codice = a.codice_stand
LEFT JOIN core.stand sp ON sp.codice = p.codice_stand
WHERE a.id_espositore IS NOT NULL OR u.precedente IS NOT NULL;
COMMENT ON VIEW mart.rinnovi_espositore IS
    'Una riga per edizione ed espositore presente nell''edizione o in quella precedente: tornato, nuovo, perso '
    '(perso da confermare finche'' l''edizione non inizia). 2024: stato NULL, nessuna edizione precedente';

DROP VIEW IF EXISTS mart.rinnovi_edizione CASCADE;
CREATE VIEW mart.rinnovi_edizione AS
SELECT e.anno                                                                            AS edizione,
       min(r.edizione_precedente)                                                        AS edizione_precedente,
       CASE WHEN e.data_fine < current_date THEN 'completa' ELSE 'in corso' END          AS stato_dati,
       count(r.codice_stand)                                                             AS espositori,
       count(r.codice_stand_precedente)                                                  AS espositori_precedenti,
       count(*) FILTER (WHERE r.stato = 'tornato')                                       AS tornati,
       count(*) FILTER (WHERE r.stato = 'nuovo')                                         AS nuovi,
       count(*) FILTER (WHERE r.stato IN ('perso', 'perso da confermare'))               AS persi,
       bool_or(r.stato = 'perso da confermare')                                          AS persi_da_confermare,
       CASE WHEN min(r.edizione_precedente) IS NOT NULL THEN
           round(100.0 * count(*) FILTER (WHERE r.stato = 'tornato')
                 / nullif(count(r.codice_stand_precedente), 0), 1) END                   AS tasso_rinnovo_pct,
       count(*) FILTER (WHERE r.rinnovo_dichiarato)                                      AS rinnovi_dichiarati,
       count(*) FILTER (WHERE r.codice_stand IS NOT NULL AND r.stato IS NOT NULL
                          AND r.rinnovo_dichiarato <> (r.stato = 'tornato'))             AS rinnovi_flag_diversi
FROM core.edizione e
LEFT JOIN mart.rinnovi_espositore r ON r.edizione = e.anno
GROUP BY e.anno, e.data_fine;
COMMENT ON VIEW mart.rinnovi_edizione IS
    'Tornati, nuovi e persi per edizione; tasso di rinnovo = tornati / espositori dell''edizione precedente. '
    '2025: 70 tornati, 40 nuovi, 18 persi, 79,5%. rinnovi_flag_diversi confronta il flag rinnovo del contratto con il calcolo';
