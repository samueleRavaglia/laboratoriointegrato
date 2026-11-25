-- Supporto alle letture del cruscotto (F-18). L'API legge solo mart con il ruolo arcade_mart_lettura (F-20):
-- quello che le serve di core (nomi, calendario, ultimo passaggio) passa da qui, senza dati personali.

-- Padiglioni con il nome da mostrare sullo schermo
DROP VIEW IF EXISTS mart.padiglione CASCADE;
CREATE VIEW mart.padiglione AS
SELECT codice, nome FROM core.padiglione;
COMMENT ON VIEW mart.padiglione IS 'Codice e nome dei padiglioni (P1 Console & PC…), per le etichette delle interfacce';

-- Giorni di fiera di ogni edizione: servono per trovare lo stesso giorno dell'anno prima (giorno_fiera)
DROP VIEW IF EXISTS mart.giorno_fiera CASCADE;
CREATE VIEW mart.giorno_fiera AS
SELECT edizione, data, giorno_fiera FROM core.data WHERE edizione IS NOT NULL;
COMMENT ON VIEW mart.giorno_fiera IS 'Calendario dei giorni di fiera: edizione, data, giorno 1-3';

-- Ultimo passaggio valido per varco e giorno: lo schermo mostra da quanto un varco non vede nessuno
DROP VIEW IF EXISTS mart.ultimo_passaggio_varco CASCADE;
CREATE VIEW mart.ultimo_passaggio_varco AS
SELECT i.edizione,
       (i.letto_il AT TIME ZONE 'Europe/Rome')::date AS data,
       i.varco,
       max(i.letto_il)                              AS ultimo_passaggio_il
FROM core.ingresso i
WHERE i.stato = 'valido'
GROUP BY 1, 2, 3;
COMMENT ON VIEW mart.ultimo_passaggio_varco IS 'Istante dell''ultimo ingresso valido per edizione, giorno e varco';
