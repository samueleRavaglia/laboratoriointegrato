-- Stato dei pagamenti (DIR-04, stessa regola di COM-09 in Dataverse). Lo stato non si salva: si calcola qui, oggi.
--   pagato      = pagato_il valorizzata
--   da pagare   = non pagato, scadenza oggi o futura
--   in ritardo  = non pagato, scadenza passata da non piu' di giorni_insoluto giorni (core.parametro)
--   insoluto    = non pagato, scadenza passata da piu' di giorni_insoluto giorni
-- pagato_in_ritardo e' a parte: pagato, ma dopo la scadenza.
-- Importi: core.pagamento.importo_eur quando c'e' (dal 2026, via API). Nei dati storici manca: si stima con la quota di
-- acconto del listino (COND-ACCONTO, 30%) sull'imponibile, il saldo e' il resto; importo_stimato = true.
-- Un pagamento storico senza data e' segnalato con A02: risulta insoluto, ma puo' essere una registrazione mancante.
-- ATTENZIONE: la regola e' scritta anche in Dataverse (COM-09). Se cambia qui va cambiata li', e viceversa.

DROP VIEW IF EXISTS mart.pagamenti_stato CASCADE;
CREATE VIEW mart.pagamenti_stato AS
WITH par AS (
    SELECT coalesce(max(valore) FILTER (WHERE chiave = 'giorni_insoluto'), 30)::int AS giorni_insoluto
    FROM core.parametro
),
quota AS (   -- quota di acconto dell'edizione; se il listino dell'edizione non la ha (2024, 2025), la piu' recente
    SELECT e.anno AS edizione,
           (SELECT l.prezzo_unitario_eur FROM core.listino_voce l
            WHERE l.codice = 'COND-ACCONTO' AND l.prezzo_unitario_eur IS NOT NULL
            ORDER BY (l.edizione = e.anno) DESC, l.edizione DESC
            LIMIT 1) AS quota_acconto
    FROM core.edizione e
)
SELECT p.id_contratto,
       c.edizione,
       c.id_espositore,
       x.ragione_sociale,
       c.codice_stand,
       p.tipo,
       p.scadenza,
       p.pagato_il,
       coalesce(p.importo_eur,
                CASE p.tipo WHEN 'acconto' THEN round(c.imponibile_eur * q.quota_acconto, 2)
                            ELSE c.imponibile_eur - round(c.imponibile_eur * q.quota_acconto, 2) END) AS importo_eur,
       p.importo_eur IS NULL                                                       AS importo_stimato,
       CASE WHEN p.pagato_il IS NOT NULL                              THEN 'pagato'
            WHEN p.scadenza >= current_date                           THEN 'da pagare'
            WHEN current_date - p.scadenza <= par.giorni_insoluto     THEN 'in ritardo'
            ELSE 'insoluto' END                                                     AS stato,
       CASE WHEN p.pagato_il IS NOT NULL THEN greatest(p.pagato_il - p.scadenza, 0)
            ELSE greatest(current_date - p.scadenza, 0) END                         AS giorni_ritardo,
       coalesce(p.pagato_il > p.scadenza, false)                                    AS pagato_in_ritardo,
       EXISTS (SELECT 1 FROM qualita.anomalia a
               WHERE a.codice = 'A02' AND a.chiave = p.id_contratto)                AS segnalato_a02
FROM core.pagamento p
JOIN core.contratto c  ON c.id = p.id_contratto
JOIN core.espositore x ON x.id = c.id_espositore
JOIN quota q ON q.edizione = c.edizione
CROSS JOIN par;
COMMENT ON VIEW mart.pagamenti_stato IS
    'Un pagamento (acconto o saldo) per contratto con lo stato calcolato a oggi: pagato, da pagare, in ritardo, insoluto. '
    'Soglia insoluto in core.parametro.giorni_insoluto. Regola duplicata in Dataverse (COM-09): tenerle allineate';

DROP VIEW IF EXISTS mart.incassi_edizione CASCADE;
CREATE VIEW mart.incassi_edizione AS
SELECT e.anno                                                                          AS edizione,
       CASE WHEN e.data_fine < current_date THEN 'completa' ELSE 'in corso' END        AS stato_dati,
       count(p.id_contratto)                                                           AS pagamenti,
       count(*) FILTER (WHERE p.stato = 'pagato')                                      AS pagati,
       count(*) FILTER (WHERE p.stato = 'da pagare')                                   AS da_pagare,
       count(*) FILTER (WHERE p.stato = 'in ritardo')                                  AS in_ritardo,
       count(*) FILTER (WHERE p.stato = 'insoluto')                                    AS insoluti,
       count(*) FILTER (WHERE p.pagato_in_ritardo)                                     AS pagati_in_ritardo,
       coalesce(sum(p.importo_eur), 0)                                                 AS importo_totale_eur,
       coalesce(sum(p.importo_eur) FILTER (WHERE p.stato = 'pagato'), 0)               AS incassato_eur,
       coalesce(sum(p.importo_eur) FILTER (WHERE p.stato IN ('da pagare', 'in ritardo')), 0) AS da_incassare_eur,
       coalesce(sum(p.importo_eur) FILTER (WHERE p.stato = 'insoluto'), 0)             AS insoluto_eur,
       count(*) FILTER (WHERE p.stato = 'insoluto' AND p.segnalato_a02)                AS insoluti_segnalati_a02
FROM core.edizione e
LEFT JOIN mart.pagamenti_stato p ON p.edizione = e.anno
GROUP BY e.anno, e.data_fine;
COMMENT ON VIEW mart.incassi_edizione IS
    'Incassato, da incassare e insoluto per edizione. insoluti_segnalati_a02 = insoluti storici senza data di pagamento (A02)';
