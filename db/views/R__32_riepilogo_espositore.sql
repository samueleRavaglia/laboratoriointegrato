-- Riepilogo post-fiera dell'espositore (POR-10): una riga per edizione ed espositore con un contratto.
-- Legge le viste di R__30_stand.sql: se quel file cambia, il suo DROP ... CASCADE cancella anche questa vista,
-- quindi va rilanciato pure questo (basta modificarne un commento). t015 controlla che la vista ci sia.
--
-- Regole:
--   visite             scansioni agli stand dell'espositore nelle ore di apertura; NULL senza scanner, mai 0 (A15, A16)
--   visite_anno_prima  le sue visite nell'edizione precedente, anche con un altro stand; NULL se non c'erano dati
--   differenza_pct     (visite - anno prima) / anno prima; NULL se manca uno dei due
--   momento_*          l'ora con piu' visite (a parita', la prima)
--   prelazione         true finche' l'espositore non ha un contratto per un'edizione successiva: chi ha esposto ha
--                      diritto allo stesso stand (docs/process/processo-vendita.md). La scadenza non e' in core.
-- Nessun dato personale. Il portale filtra sempre sull'espositore (R__94_portale_riepilogo.sql).

DROP VIEW IF EXISTS mart.riepilogo_espositore CASCADE;
CREATE VIEW mart.riepilogo_espositore AS
WITH partecipazione AS (
    SELECT DISTINCT edizione, id_espositore FROM core.contratto
),
visite AS (
    SELECT edizione, id_espositore, sum(visite)::int AS visite       -- somma di soli NULL = NULL
    FROM mart.visite_stand_oraria
    GROUP BY edizione, id_espositore
),
migliore AS (
    SELECT DISTINCT ON (edizione, id_espositore) edizione, id_espositore, data, ora, visite
    FROM mart.visite_stand_oraria
    WHERE visite IS NOT NULL
    ORDER BY edizione, id_espositore, visite DESC, data, ora
),
contatti AS (
    SELECT edizione, id_espositore, sum(contatti_esportabili)::int AS esportabili
    FROM mart.contatti_stand
    GROUP BY edizione, id_espositore
)
SELECT p.edizione,
       p.id_espositore,
       v.visite,
       prima.visite                                                                    AS visite_anno_prima,
       round(100.0 * (v.visite - prima.visite) / nullif(prima.visite, 0), 1)           AS differenza_pct,
       m.data                                                                          AS momento_data,
       m.ora                                                                           AS momento_ora,
       m.visite                                                                        AS momento_visite,
       c.esportabili                                                                   AS contatti_esportabili,
       NOT EXISTS (SELECT 1 FROM core.contratto s
                   WHERE s.id_espositore = p.id_espositore AND s.edizione > p.edizione) AS prelazione
FROM partecipazione p
LEFT JOIN visite v   ON v.edizione = p.edizione AND v.id_espositore = p.id_espositore
LEFT JOIN visite prima
       ON prima.id_espositore = p.id_espositore
      AND prima.edizione = (SELECT max(e.anno) FROM core.edizione e WHERE e.anno < p.edizione)
LEFT JOIN migliore m ON m.edizione = p.edizione AND m.id_espositore = p.id_espositore
LEFT JOIN contatti c ON c.edizione = p.edizione AND c.id_espositore = p.id_espositore;
COMMENT ON VIEW mart.riepilogo_espositore IS
    'Riepilogo post-fiera per edizione ed espositore (POR-10): visite, confronto con l''anno prima, ora migliore, '
    'contatti esportabili, prelazione. Filtrare sempre sull''espositore del token';
