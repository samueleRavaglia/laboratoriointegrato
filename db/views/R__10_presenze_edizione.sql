-- Visitatori per edizione e conversione biglietti -> ingressi (STF-04, KPI "visitatori").
-- Fonte unica: cruscotto, portale e Power BI leggono queste viste e non ricalcolano.
--   biglietti venduti != persone vendute (un Family copre 4 persone) != presenze (passaggi validi ai varchi)

DROP VIEW IF EXISTS mart.conversione_biglietti CASCADE;
CREATE VIEW mart.conversione_biglietti AS
WITH usati AS (
    SELECT DISTINCT codice_biglietto FROM core.ingresso WHERE stato = 'valido'
)
SELECT b.edizione,
       b.tipo_biglietto,
       count(*)                                                    AS biglietti_venduti,
       sum(b.persone)                                              AS persone_vendute,
       count(u.codice_biglietto)                                   AS biglietti_usati,
       round(100.0 * count(u.codice_biglietto) / count(*), 1)      AS conversione_pct
FROM core.biglietto b
LEFT JOIN usati u ON u.codice_biglietto = b.id
GROUP BY b.edizione, b.tipo_biglietto;
COMMENT ON VIEW mart.conversione_biglietti IS
    'Quanti biglietti venduti diventano almeno un ingresso, per edizione e tipo. Domanda del brief: "quanti biglietti diventano ingressi?"';

DROP VIEW IF EXISTS mart.presenze_edizione CASCADE;
CREATE VIEW mart.presenze_edizione AS
SELECT e.anno                                                                   AS edizione,
       coalesce(c.biglietti_venduti, 0)                                         AS biglietti_venduti,
       coalesce(c.persone_vendute, 0)                                           AS persone_vendute,
       coalesce(c.biglietti_usati, 0)                                           AS biglietti_usati,
       round(100.0 * c.biglietti_usati / nullif(c.biglietti_venduti, 0), 1)     AS conversione_pct,
       count(i.id) FILTER (WHERE i.stato = 'valido')                            AS presenze,
       count(i.id) FILTER (WHERE i.stato = 'doppia_lettura')                    AS doppie_letture,
       count(i.id) FILTER (WHERE i.stato = 'codice_sconosciuto')                AS codici_sconosciuti,
       count(i.id) FILTER (WHERE i.stato = 'antipassback')                      AS antipassback
FROM core.edizione e
LEFT JOIN (
    SELECT edizione, sum(biglietti_venduti) AS biglietti_venduti, sum(persone_vendute) AS persone_vendute,
           sum(biglietti_usati) AS biglietti_usati
    FROM mart.conversione_biglietti GROUP BY edizione
) c ON c.edizione = e.anno
LEFT JOIN core.ingresso i ON i.edizione = e.anno
GROUP BY e.anno, c.biglietti_venduti, c.persone_vendute, c.biglietti_usati;
COMMENT ON VIEW mart.presenze_edizione IS
    'KPI visitatori: presenze = passaggi validi ai varchi (stato valido in core.ingresso). 2024: 45.660, 2025: 54.599';
