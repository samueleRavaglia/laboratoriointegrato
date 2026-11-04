-- Commerciale, anagrafiche: espositori, planimetria e listini dai fogli Excel (CSV in data/export).
-- I fogli arrivano gia' tipizzati da excel_to_csv.py: date ISO, numeri con il punto, booleani true/false.
-- Listini 2024 e 2025 non esistono nei file (A03): si ricostruiscono dalle righe dei contratti, con gli stessi codici del 2026.

CREATE TEMP TABLE n_espositore AS
SELECT riga::int AS riga, id_espositore AS id, ragione_sociale, nullif(partita_iva, '') AS partita_iva,
       nullif(settore, '') AS settore, nullif(citta, '') AS citta,
       nullif(referente, '') AS referente, nullif(email_referente, '') AS email_referente
FROM staging.commerciale_espositori;

CREATE TEMP TABLE n_stand AS
SELECT riga::int AS riga, codice_stand AS codice, padiglione, mq::numeric(6,1) AS mq, posizione, attivo_dal::smallint AS attivo_dal
FROM staging.commerciale_planimetria;

-- Listino 2026: com'e' nel foglio. "da planimetria" e celle vuote non sono una disponibilita'.
CREATE TEMP TABLE n_listino AS
SELECT 2026::smallint AS edizione, codice, voce, unita,
       nullif(prezzo_unitario_eur, '')::numeric(10,4) AS prezzo_unitario_eur,
       CASE WHEN disponibilita ~ '^\d+$' THEN disponibilita::int END AS disponibilita,
       nullif(note, '') AS note,
       1 AS prezzi_trovati
FROM staging.commerciale_listino_2026;

-- Listini 2024 e 2025 ricostruiti (A03). Una riga per voce ed edizione; prezzi_trovati > 1 = prezzi incoerenti.
--   SPAZIO-Pn     prezzo al m2 delle righe SPAZIO degli stand del padiglione
--   MAGG-<pos.>   maggiorazione / importo dell'area dello stesso contratto (percentuale, come nel listino 2026)
--   EX-*, SP-*    prezzo unitario della riga
INSERT INTO n_listino (edizione, codice, voce, unita, prezzo_unitario_eur, disponibilita, note, prezzi_trovati)
WITH righe AS (
    SELECT c.edizione::smallint AS edizione, p.padiglione, p.posizione, r.id_contratto, r.codice_voce,
           r.prezzo_unitario_eur::numeric AS prezzo, r.importo_eur::numeric AS importo
    FROM staging.commerciale_righe_contratto r
    JOIN staging.commerciale_contratti c   ON c.id_contratto = r.id_contratto
    JOIN staging.commerciale_planimetria p ON p.codice_stand = c.codice_stand
),
ricostruite AS (
    SELECT edizione, 'SPAZIO-' || padiglione AS codice, prezzo AS valore FROM righe WHERE codice_voce = 'SPAZIO'
    UNION ALL
    SELECT m.edizione, 'MAGG-' || upper(m.posizione), round(m.importo / a.importo, 4)
    FROM righe m JOIN righe a ON a.id_contratto = m.id_contratto AND a.codice_voce = 'SPAZIO'
    WHERE m.codice_voce = 'MAGG'
    UNION ALL
    SELECT edizione, codice_voce, prezzo FROM righe WHERE codice_voce LIKE 'EX-%' OR codice_voce LIKE 'SP-%'
)
SELECT r.edizione, r.codice, coalesce(l.voce, r.codice), coalesce(l.unita, ''),
       min(r.valore), NULL, 'Ricostruito dalle righe dei contratti (A03)', count(DISTINCT r.valore)::int
FROM ricostruite r
LEFT JOIN staging.commerciale_listino_2026 l ON l.codice = r.codice
GROUP BY r.edizione, r.codice, l.voce, l.unita;
