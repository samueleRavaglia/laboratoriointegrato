-- Simulatore di giornata (STF-07): quando e' attivo, l'API usa un orologio accelerato al posto dell'ora vera.
-- Lo stato sta in core.parametro, scritto da scripts/simula-giornata.sh (tre righe "simulazione_*", in secondi
-- dal 1970). Senza quelle righe la vista e' vuota e l'API usa l'ora vera.
--   ora simulata = inizio_simulato + (adesso - inizio_reale) x velocita, ferma a fine_simulata se c'e'

DROP VIEW IF EXISTS mart.simulazione CASCADE;
CREATE VIEW mart.simulazione AS
SELECT to_timestamp(reale.valore)    AS inizio_reale,
       to_timestamp(simulato.valore) AS inizio_simulato,
       velocita.valore               AS velocita,
       to_timestamp(fine.valore)     AS fine_simulata
FROM core.parametro reale
JOIN core.parametro simulato ON simulato.chiave = 'simulazione_inizio_simulato'
JOIN core.parametro velocita ON velocita.chiave = 'simulazione_velocita'
LEFT JOIN core.parametro fine ON fine.chiave = 'simulazione_fine_simulata'
WHERE reale.chiave = 'simulazione_inizio_reale';
COMMENT ON VIEW mart.simulazione IS
    'Simulazione in corso (STF-07): inizio reale, ora simulata di partenza, velocita'' e ora a cui l''orologio si ferma. Vuota = ora vera';
