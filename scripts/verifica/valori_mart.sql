-- I valori delle viste mart per scripts/verifica-numeri.sh (DIR-09): un solo oggetto JSON.
-- Solo le edizioni chiuse (2024 e 2025): il 2026 cambia mentre si controlla. Nessun dato personale.
SELECT json_build_object(
  'ingressi', (SELECT json_agg(x) FROM (
      SELECT edizione, data, padiglione, ora, sum(ingressi)::int AS ingressi
      FROM mart.ingressi_orari WHERE edizione < 2026
      GROUP BY edizione, data, padiglione, ora) x),
  'presenza', (SELECT json_agg(x) FROM (
      SELECT edizione, data, to_char(istante AT TIME ZONE 'Europe/Rome', 'YYYY-MM-DD"T"HH24:MI') AS istante,
             padiglione, presenza_stimata
      FROM mart.presenza_stimata WHERE edizione < 2026) x),
  'edizioni', (SELECT json_agg(x) FROM (
      SELECT edizione, presenze, biglietti_venduti, conversione_pct, antipassback + codici_sconosciuti AS tentativi
      FROM mart.presenze_edizione WHERE edizione < 2026 ORDER BY edizione) x),
  'espositori', (SELECT json_agg(x) FROM (
      SELECT c.id_espositore AS codice,
             (SELECT sum(v.visite)::int FROM mart.visite_stand_oraria v
               WHERE v.edizione = 2025 AND v.id_espositore = c.id_espositore) AS visite,
             sum(c.contatti_raccolti)::int    AS raccolti,
             sum(c.contatti_esportabili)::int AS esportabili
      FROM mart.contatti_stand c WHERE c.edizione = 2025
      GROUP BY c.id_espositore ORDER BY c.id_espositore) x),
  'stand_2025', (SELECT row_to_json(x) FROM (
      SELECT stand_con_scanner, visite, contatti_raccolti, contatti_esportabili, costo_per_contatto
      FROM mart.costo_per_contatto WHERE edizione = 2025 AND padiglione = 'TOTALE') x),
  'vendite', (SELECT json_agg(x) FROM (
      SELECT edizione, espositori, ricavo_eur, saturazione_mq_pct
      FROM mart.vendite_padiglione WHERE padiglione = 'TOTALE' AND edizione < 2026 ORDER BY edizione) x),
  'picco', (SELECT json_agg(x) FROM (
      SELECT DISTINCT ON (edizione) edizione, picco, data, to_char(ora_picco, 'HH24:MI') AS ora
      FROM mart.picco_presenza WHERE padiglione = 'TOTALE' AND edizione < 2026
      ORDER BY edizione, picco DESC) x)
);
