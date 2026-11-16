-- Viste per il portale espositori (POR-12, per POR-07, POR-09, POR-11). Schede "stand e portale" del dizionario KPI.
-- Leggono core.visita_stand_oraria e core.contatto_stand, popolate dalle trasformazioni degli stand (F-12)
-- e dal 2026 dall'API (POR-03).
--
-- Tutele scritte qui, cosi' valgono per ogni consumatore e un endpoint non le puo' dimenticare:
--   - nessuna email: l'email sta in core.persona_contatto e non passa da nessuna vista mart
--   - minori (fasce con core.fascia_eta.minore) mai esportabili, anche con consenso (A18); consenso vuoto = no (A19)
--   - profilo del pubblico solo aggregato, celle sotto core.parametro.soglia_celle_minima oscurate (A20)
--   - media del padiglione solo con almeno core.parametro.min_stand_confronto stand nel campione
-- Le viste contengono tutti gli stand: il portale filtra SEMPRE sull'id espositore del token (SECURITY.md, POR-08).
-- Le viste che dipendono da altre stanno in questo file (Flyway rilancia solo il file modificato).

-- ---------------------------------------------------------------------------------------------------------------
-- Visite per stand, giorno e ora. Sono visite (scansioni), non visitatori unici (A17).
-- Una riga per ogni contratto e ogni fascia oraria di apertura dei giorni di fiera, nelle edizioni con dati degli stand.
-- visite NULL = dato mancante (A15, ora senza riga) o stand senza scanner (A16, con_scanner = false): mai 0.
DROP VIEW IF EXISTS mart.visite_stand_oraria CASCADE;
CREATE VIEW mart.visite_stand_oraria AS
WITH par AS (
    SELECT max(valore) FILTER (WHERE chiave = 'ora_apertura')::int AS apertura,
           max(valore) FILTER (WHERE chiave = 'ora_chiusura')::int AS chiusura
    FROM core.parametro
),
edizioni_con_dati AS (
    SELECT DISTINCT edizione FROM core.visita_stand_oraria
),
fasce AS (
    SELECT d.edizione, d.data, d.giorno_fiera, h AS ora,
           (d.data + make_interval(hours => h)) AT TIME ZONE 'Europe/Rome' AS ora_inizio
    FROM core.data d
    CROSS JOIN par
    CROSS JOIN generate_series(par.apertura, par.chiusura - 1) AS h
    WHERE d.edizione IN (SELECT edizione FROM edizioni_con_dati)
),
con_scanner AS (
    SELECT DISTINCT edizione, codice_stand FROM core.visita_stand_oraria
)
SELECT c.edizione,
       c.codice_stand,
       s.padiglione,
       c.id_espositore,
       f.data,
       f.giorno_fiera,
       f.ora,
       f.ora_inizio,
       k.codice_stand IS NOT NULL       AS con_scanner,
       v.scansioni                      AS visite
FROM core.contratto c
JOIN core.stand s ON s.codice = c.codice_stand
JOIN fasce f      ON f.edizione = c.edizione
LEFT JOIN con_scanner k ON k.edizione = c.edizione AND k.codice_stand = c.codice_stand
LEFT JOIN core.visita_stand_oraria v
       ON v.edizione = c.edizione AND v.codice_stand = c.codice_stand AND v.ora_inizio = f.ora_inizio;
COMMENT ON VIEW mart.visite_stand_oraria IS
    'Visite (scansioni) per contratto, giorno e ora di apertura. NULL = dato mancante (A15) o senza scanner (A16), mai 0. '
    '2025: 35.301 visite su 84 stand con scanner';

-- ---------------------------------------------------------------------------------------------------------------
-- Confronto con la media del padiglione: visite del proprio stand e media per stand del padiglione nella stessa ora.
-- Campione = stand del padiglione con un dato in quell'ora (il proprio compreso). Sotto min_stand_confronto la media
-- e' NULL: con pochi stand permetterebbe di risalire a un concorrente. Nessuna colonna di un altro stand.
DROP VIEW IF EXISTS mart.confronto_padiglione_stand CASCADE;
CREATE VIEW mart.confronto_padiglione_stand AS
WITH par AS (
    SELECT coalesce(max(valore) FILTER (WHERE chiave = 'min_stand_confronto'), 5)::int AS min_stand
    FROM core.parametro
),
v AS (
    SELECT vs.*,
           count(vs.visite) OVER w AS stand_nel_campione,
           avg(vs.visite)   OVER w AS media
    FROM mart.visite_stand_oraria vs
    WHERE vs.con_scanner
    WINDOW w AS (PARTITION BY vs.edizione, vs.padiglione, vs.ora_inizio)
)
SELECT v.edizione,
       v.padiglione,
       v.codice_stand,
       v.id_espositore,
       v.data,
       v.giorno_fiera,
       v.ora,
       v.visite,
       v.stand_nel_campione,
       CASE WHEN v.stand_nel_campione >= par.min_stand THEN round(v.media, 1) END AS media_padiglione
FROM v CROSS JOIN par;
COMMENT ON VIEW mart.confronto_padiglione_stand IS
    'Visite dello stand e media per stand del padiglione nella stessa ora. Media NULL sotto min_stand_confronto stand '
    '(core.parametro). Filtrare sempre sull''espositore del token';

-- ---------------------------------------------------------------------------------------------------------------
-- Contatti raccolti per stand, e quanti si possono esportare all'espositore.
--   esportabili = consenso marketing si' e fascia non di minori (A18, A19); l'export vero e' POR-09
-- Stand senza scanner: conteggi NULL, non 0 (A16).
DROP VIEW IF EXISTS mart.contatti_stand CASCADE;
CREATE VIEW mart.contatti_stand AS
WITH k AS (
    SELECT k.edizione, k.codice_stand,
           count(*)                                                     AS raccolti,
           count(*) FILTER (WHERE k.consenso_marketing AND NOT f.minore)  AS esportabili,
           count(*) FILTER (WHERE f.minore)                             AS minori,
           count(*) FILTER (WHERE NOT k.consenso_marketing)             AS senza_consenso
    FROM core.contatto_stand k
    JOIN core.fascia_eta f ON f.codice = k.fascia_eta
    GROUP BY k.edizione, k.codice_stand
),
con_scanner AS (
    SELECT edizione, codice_stand FROM core.visita_stand_oraria
    UNION
    SELECT edizione, codice_stand FROM core.contatto_stand
)
SELECT c.edizione,
       c.codice_stand,
       s.padiglione,
       c.id_espositore,
       x.codice_stand IS NOT NULL                                             AS con_scanner,
       CASE WHEN x.codice_stand IS NOT NULL THEN coalesce(k.raccolti, 0) END       AS contatti_raccolti,
       CASE WHEN x.codice_stand IS NOT NULL THEN coalesce(k.esportabili, 0) END    AS contatti_esportabili,
       CASE WHEN x.codice_stand IS NOT NULL THEN coalesce(k.minori, 0) END         AS contatti_minori,
       CASE WHEN x.codice_stand IS NOT NULL THEN coalesce(k.senza_consenso, 0) END AS contatti_senza_consenso
FROM core.contratto c
JOIN core.stand s ON s.codice = c.codice_stand
LEFT JOIN con_scanner x ON x.edizione = c.edizione AND x.codice_stand = c.codice_stand
LEFT JOIN k             ON k.edizione = c.edizione AND k.codice_stand = c.codice_stand
WHERE c.edizione IN (SELECT edizione FROM con_scanner);
COMMENT ON VIEW mart.contatti_stand IS
    'Contatti raccolti ed esportabili per contratto e stand (consenso si'', nessun minore). Nessuna email. '
    '2025: 1.707 raccolti, 1.684 esportabili (14 minori, 9 consensi vuoti)';

-- ---------------------------------------------------------------------------------------------------------------
-- Profilo del pubblico dei contatti dello stand (fascia d'eta', provincia), solo aggregato.
-- Le celle con meno di soglia_celle_minima contatti (A20) si raccolgono in una riga "altre", mostrata solo se a sua
-- volta raggiunge la soglia: una cella piccola non compare mai da sola. oscurato = true quando il numero e' nascosto.
DROP VIEW IF EXISTS mart.contatti_stand_profilo CASCADE;
CREATE VIEW mart.contatti_stand_profilo AS
WITH par AS (
    SELECT coalesce(max(valore) FILTER (WHERE chiave = 'soglia_celle_minima'), 10)::int AS soglia
    FROM core.parametro
),
celle AS (
    SELECT k.edizione, k.codice_stand, k.id_espositore, 'fascia_eta'::text AS dimensione, k.fascia_eta AS valore,
           count(*) AS contatti
    FROM core.contatto_stand k GROUP BY 1, 2, 3, 5
    UNION ALL
    SELECT k.edizione, k.codice_stand, k.id_espositore, 'provincia', k.provincia, count(*)
    FROM core.contatto_stand k GROUP BY 1, 2, 3, 5
),
raggruppate AS (
    SELECT c.edizione, c.codice_stand, c.id_espositore, c.dimensione,
           CASE WHEN c.contatti >= par.soglia THEN c.valore ELSE 'altre' END AS valore,
           sum(c.contatti) AS contatti
    FROM celle c CROSS JOIN par
    GROUP BY 1, 2, 3, 4, 5
)
SELECT r.edizione,
       r.codice_stand,
       s.padiglione,
       r.id_espositore,
       r.dimensione,
       r.valore,
       CASE WHEN r.contatti >= par.soglia THEN r.contatti END AS contatti,
       r.contatti < par.soglia                                AS oscurato
FROM raggruppate r
JOIN core.stand s ON s.codice = r.codice_stand
CROSS JOIN par;
COMMENT ON VIEW mart.contatti_stand_profilo IS
    'Contatti dello stand per fascia d''eta'' e provincia. Celle sotto soglia_celle_minima raccolte in "altre"; '
    'contatti NULL e oscurato = true se anche "altre" e'' sotto soglia (A20)';
