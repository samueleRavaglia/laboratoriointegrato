-- Commerciale, anagrafiche -> core.espositore, core.stand, core.listino_voce.
-- Espositori e stand si aggiornano senza cancellare: contatti, visite e contratti 2026 (da Power Apps) li referenziano.

INSERT INTO core.espositore (id, ragione_sociale, partita_iva, settore, citta, referente, email_referente)
SELECT id, ragione_sociale, partita_iva, settore, citta, referente, email_referente FROM n_espositore
ON CONFLICT (id) DO UPDATE SET
    ragione_sociale = EXCLUDED.ragione_sociale, partita_iva = EXCLUDED.partita_iva, settore = EXCLUDED.settore,
    citta = EXCLUDED.citta, referente = EXCLUDED.referente, email_referente = EXCLUDED.email_referente;

INSERT INTO core.stand (codice, padiglione, mq, posizione, attivo_dal)
SELECT s.codice, s.padiglione, s.mq, s.posizione, s.attivo_dal FROM n_stand s
WHERE EXISTS (SELECT 1 FROM core.padiglione p WHERE p.codice = s.padiglione)
  AND s.posizione IN ('linea', 'angolo', 'penisola', 'isola')
ON CONFLICT (codice) DO UPDATE SET
    padiglione = EXCLUDED.padiglione, mq = EXCLUDED.mq, posizione = EXCLUDED.posizione, attivo_dal = EXCLUDED.attivo_dal;

-- Listini: si riscrivono le edizioni presenti nel file (2026) o ricostruite (2024, 2025)
DELETE FROM core.listino_voce WHERE edizione IN (SELECT DISTINCT edizione FROM n_listino);
INSERT INTO core.listino_voce (edizione, codice, voce, unita, prezzo_unitario_eur, disponibilita, note)
SELECT edizione, codice, voce, unita, prezzo_unitario_eur, disponibilita, note FROM n_listino;
