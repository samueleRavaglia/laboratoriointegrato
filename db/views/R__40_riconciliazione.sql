-- Riconciliazione con i numeri del brief (F-15): i valori attesi stanno qui e solo qui, e ogni caricamento
-- li confronta con le viste mart. Se un numero non torna, scripts/carica-dati.sh si ferma e annulla tutto
-- (etl/sql/05_controllo): il database resta com'era prima, con i numeri giusti.
--
-- I valori vengono dall'analisi dei file (docs/analisi-dati.md, par. 2) e coincidono con il brief.
-- Se un numero cambia per una decisione voluta (per esempio mq_non_vendibili_p2 in core.parametro, o una regola
-- del cliente), si aggiorna la riga qui con il motivo nella colonna fonte: Flyway riapplica il file.
--
-- I valori reali li calcola una funzione e non una vista: una vista che legge le viste mart verrebbe cancellata
-- dal DROP ... CASCADE di quei file quando Flyway li riapplica, senza essere ricreata.

DROP VIEW IF EXISTS qualita.riconciliazione CASCADE;
DROP VIEW IF EXISTS qualita.valore_atteso CASCADE;
DROP FUNCTION IF EXISTS qualita.valori_reali();   -- CREATE OR REPLACE non puo' cambiare le colonne restituite

CREATE VIEW qualita.valore_atteso AS
SELECT area, ordine, indicatore, edizione::smallint AS edizione, valore::numeric AS valore, fonte
FROM (VALUES
    ('pubblico',     1, 'biglietti_venduti',                 2024, 35719,     'brief, analisi par. 2'),
    ('pubblico',     1, 'biglietti_venduti',                 2025, 42556,     'brief, analisi par. 2'),
    ('pubblico',     2, 'presenze',                          2024, 45660,     'brief, analisi par. 2 (A10-A12)'),
    ('pubblico',     2, 'presenze',                          2025, 54599,     'brief, analisi par. 2 (A10-A12)'),
    ('pubblico',     3, 'biglietti_dal_settimo_giorno_pct',  2024, 48.4,      'analisi par. 2'),
    ('pubblico',     3, 'biglietti_dal_settimo_giorno_pct',  2025, 49.2,      'analisi par. 2'),
    ('commerciale',  1, 'espositori',                        2024, 88,        'brief, analisi par. 2'),
    ('commerciale',  1, 'espositori',                        2025, 110,       'brief, analisi par. 2'),
    ('commerciale',  2, 'ricavo_eur',                        2024, 706310.35, 'brief, analisi par. 2'),
    ('commerciale',  2, 'ricavo_eur',                        2025, 821730.60, 'brief, analisi par. 2'),
    ('commerciale',  3, 'saturazione_mq_pct',                2024, 66.1,      'kpi-dictionary, mq_non_vendibili_p2 = 0'),
    ('commerciale',  3, 'saturazione_mq_pct',                2025, 70.8,      'kpi-dictionary, mq_non_vendibili_p2 = 0'),
    ('commerciale',  4, 'saturazione_stand_pct',             2024, 76.5,      'kpi-dictionary'),
    ('commerciale',  4, 'saturazione_stand_pct',             2025, 84.6,      'kpi-dictionary'),
    ('commerciale',  5, 'ricavo_per_mq_venduto',             2024, 233.26,    'kpi-dictionary'),
    ('commerciale',  5, 'ricavo_per_mq_venduto',             2025, 248.03,    'kpi-dictionary'),
    ('commerciale',  6, 'ricavo_per_mq_disponibile',         2024, 154.22,    'kpi-dictionary, mq_non_vendibili_p2 = 0'),
    ('commerciale',  6, 'ricavo_per_mq_disponibile',         2025, 175.70,    'kpi-dictionary, mq_non_vendibili_p2 = 0'),
    ('rinnovi',      1, 'espositori_tornati',                2025, 70,        'analisi par. 2 (A01, abbinamento 2024)'),
    ('rinnovi',      2, 'espositori_persi',                  2025, 18,        'analisi par. 2'),
    ('rinnovi',      3, 'espositori_nuovi',                  2025, 40,        'analisi par. 2'),
    ('rinnovi',      4, 'tasso_rinnovo_pct',                 2025, 79.5,      'analisi par. 2'),
    ('rinnovi',      5, 'flag_rinnovo_incoerenti',           2025, 0,         'flag rinnovo dei contratti coerente con gli espositori tornati'),
    ('pagamenti',    1, 'acconti_senza_data',                2024, 1,         'analisi, A02'),
    ('pagamenti',    1, 'acconti_senza_data',                2025, 7,         'analisi, A02'),
    ('pagamenti',    2, 'saldi_senza_data',                  2024, 3,         'analisi, A02'),
    ('pagamenti',    2, 'saldi_senza_data',                  2025, 5,         'analisi, A02'),
    ('pagamenti',    3, 'senza_data_non_segnalati_a02',      2024, 0,         'ogni pagamento senza data e'' segnalato A02'),
    ('pagamenti',    3, 'senza_data_non_segnalati_a02',      2025, 0,         'ogni pagamento senza data e'' segnalato A02'),
    ('stand',        1, 'visite',                            2025, 35301,     'analisi, A14-A17'),
    ('stand',        2, 'stand_con_scanner',                 2025, 84,        'analisi, A16'),
    ('stand',        3, 'stand_senza_scanner',               2025, 26,        'analisi, A16'),
    ('stand',        4, 'contatti_raccolti',                 2025, 1707,      'analisi, A18-A21'),
    ('stand',        5, 'contatti_esportabili',              2025, 1684,      'analisi, A18-A19'),
    ('stand',        6, 'contatti_minori',                   2025, 14,        'analisi, A18'),
    ('stand',        7, 'contatti_senza_consenso',           2025, 9,         'analisi, A19')
) AS v(area, ordine, indicatore, edizione, valore, fonte);
COMMENT ON VIEW qualita.valore_atteso IS
    'Numeri del brief che ogni caricamento deve ritrovare nelle viste mart (F-15). Unico posto dove sono scritti';

-- Gli stessi indicatori, letti dalle viste mart che usano API, cruscotto, portale e Power BI.
CREATE OR REPLACE FUNCTION qualita.valori_reali()
RETURNS TABLE (area text, indicatore text, edizione smallint, valore numeric)
LANGUAGE sql STABLE AS $$
    SELECT 'pubblico', x.indicatore, p.edizione::smallint, x.valore
    FROM mart.presenze_edizione p
    CROSS JOIN LATERAL (VALUES ('biglietti_venduti', p.biglietti_venduti::numeric),
                               ('presenze',          p.presenze::numeric)) AS x(indicatore, valore)
    UNION ALL
    SELECT 'pubblico', 'biglietti_dal_settimo_giorno_pct', edizione::smallint,
           max(quota_da_qui_pct) FILTER (WHERE giorni_all_apertura = 7)
    FROM mart.biglietti_anticipo GROUP BY edizione
    UNION ALL
    SELECT 'commerciale', x.indicatore, v.edizione::smallint, x.valore
    FROM mart.vendite_padiglione v
    CROSS JOIN LATERAL (VALUES ('espositori',                v.espositori::numeric),
                               ('ricavo_eur',                v.ricavo_eur::numeric),
                               ('saturazione_mq_pct',        v.saturazione_mq_pct::numeric),
                               ('saturazione_stand_pct',     v.saturazione_stand_pct::numeric),
                               ('ricavo_per_mq_venduto',     v.ricavo_per_mq_venduto::numeric),
                               ('ricavo_per_mq_disponibile', v.ricavo_per_mq_disponibile::numeric)) AS x(indicatore, valore)
    WHERE v.padiglione = 'TOTALE'
    UNION ALL
    SELECT 'rinnovi', x.indicatore, r.edizione::smallint, x.valore
    FROM mart.rinnovi_edizione r
    CROSS JOIN LATERAL (VALUES ('espositori_tornati',      r.tornati::numeric),
                               ('espositori_persi',        r.persi::numeric),
                               ('espositori_nuovi',        r.nuovi::numeric),
                               ('tasso_rinnovo_pct',       r.tasso_rinnovo_pct::numeric),
                               ('flag_rinnovo_incoerenti', r.rinnovi_flag_diversi::numeric)) AS x(indicatore, valore)
    UNION ALL
    SELECT 'pagamenti', x.indicatore, s.edizione::smallint, x.valore
    FROM (SELECT edizione,
                 count(*) FILTER (WHERE tipo = 'acconto' AND pagato_il IS NULL)  AS acconti,
                 count(*) FILTER (WHERE tipo = 'saldo' AND pagato_il IS NULL)    AS saldi,
                 count(*) FILTER (WHERE pagato_il IS NULL AND NOT segnalato_a02) AS non_segnalati
          FROM mart.pagamenti_stato GROUP BY edizione) s
    CROSS JOIN LATERAL (VALUES ('acconti_senza_data',           s.acconti::numeric),
                               ('saldi_senza_data',             s.saldi::numeric),
                               ('senza_data_non_segnalati_a02', s.non_segnalati::numeric)) AS x(indicatore, valore)
    UNION ALL
    SELECT 'stand', x.indicatore, v.edizione::smallint, x.valore
    FROM (SELECT edizione, sum(visite) AS visite,
                 count(DISTINCT codice_stand) FILTER (WHERE con_scanner)     AS con_scanner,
                 count(DISTINCT codice_stand) FILTER (WHERE NOT con_scanner) AS senza_scanner
          FROM mart.visite_stand_oraria GROUP BY edizione) v
    CROSS JOIN LATERAL (VALUES ('visite',              v.visite::numeric),
                               ('stand_con_scanner',   v.con_scanner::numeric),
                               ('stand_senza_scanner', v.senza_scanner::numeric)) AS x(indicatore, valore)
    UNION ALL
    SELECT 'stand', x.indicatore, k.edizione::smallint, x.valore
    FROM (SELECT edizione, sum(contatti_raccolti) AS raccolti, sum(contatti_esportabili) AS esportabili,
                 sum(contatti_minori) AS minori, sum(contatti_senza_consenso) AS senza_consenso
          FROM mart.contatti_stand GROUP BY edizione) k
    CROSS JOIN LATERAL (VALUES ('contatti_raccolti',       k.raccolti::numeric),
                               ('contatti_esportabili',    k.esportabili::numeric),
                               ('contatti_minori',         k.minori::numeric),
                               ('contatti_senza_consenso', k.senza_consenso::numeric)) AS x(indicatore, valore)
$$;
COMMENT ON FUNCTION qualita.valori_reali IS
    'Gli indicatori di qualita.valore_atteso letti dalle viste mart (F-15)';

CREATE VIEW qualita.riconciliazione AS
SELECT a.area, a.ordine, a.indicatore, a.edizione, a.valore AS atteso, r.valore AS reale,
       CASE WHEN r.valore = a.valore THEN 'ok' ELSE 'DIVERSO' END AS esito,
       a.fonte
FROM qualita.valore_atteso a
LEFT JOIN qualita.valori_reali() r USING (area, indicatore, edizione);
COMMENT ON VIEW qualita.riconciliazione IS
    'Atteso contro reale per ogni numero del brief; esito DIVERSO anche se nelle viste mart il dato manca (F-15)';

-- Controllo bloccante: errore se anche un solo numero delle edizioni indicate non torna. Lanciato in fondo alla
-- transazione del caricamento, annulla tutto il caricamento. Restituisce quanti numeri ha controllato.
CREATE OR REPLACE FUNCTION qualita.verifica_riconciliazione(p_edizioni smallint[])
RETURNS integer
LANGUAGE plpgsql STABLE AS $$
DECLARE
    v_controllati integer;
    v_diversi     text;
BEGIN
    SELECT count(*),
           string_agg(format('%s %s %s: atteso %s, trovato %s', area, indicatore, edizione, atteso,
                             coalesce(reale::text, 'nessun dato')), E'\n  ' ORDER BY area, ordine, edizione)
               FILTER (WHERE esito <> 'ok')
    INTO v_controllati, v_diversi
    FROM qualita.riconciliazione
    WHERE edizione = ANY (p_edizioni);

    IF v_diversi IS NOT NULL THEN
        RAISE EXCEPTION E'Riconciliazione fallita (F-15): questi numeri non tornano con il brief.\n  %', v_diversi
            USING HINT = 'Il caricamento e'' annullato e il database e'' rimasto com''era. Se il cambiamento e'' voluto, '
                         'aggiorna il valore atteso in db/views/R__40_riconciliazione.sql spiegando il motivo.';
    END IF;
    RETURN v_controllati;
END $$;
COMMENT ON FUNCTION qualita.verifica_riconciliazione IS
    'Errore se un numero del brief delle edizioni indicate non torna: blocca il caricamento (F-15)';
