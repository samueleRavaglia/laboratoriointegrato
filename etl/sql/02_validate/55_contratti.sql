-- Commerciale, contratti: regole A01, A02 e A22. Ogni contratto scartato ha il motivo in n_contratto.motivo_scarto.

-- Scarti: senza espositore, stand sconosciuto o non ancora esistente, stand gia' venduto nella stessa edizione.
-- Espositori e stand si cercano anche nelle anagrafiche dello stesso caricamento (n_espositore, n_stand):
-- 03_transform/50_anagrafiche le scrive in core solo dopo questo passo, e su un database vuoto core e' ancora vuoto.
-- Per gli stand vale lo stesso filtro di 03_transform/50_anagrafiche (padiglione noto, posizione valida).
UPDATE n_contratto c SET motivo_scarto = 'espositore'
WHERE id_espositore IS NULL
   OR (NOT EXISTS (SELECT 1 FROM core.espositore e WHERE e.id = c.id_espositore)
       AND NOT EXISTS (SELECT 1 FROM n_espositore e WHERE e.id = c.id_espositore));

UPDATE n_contratto c SET motivo_scarto = 'stand'
WHERE motivo_scarto IS NULL
  AND NOT EXISTS (SELECT 1 FROM core.stand s WHERE s.codice = c.codice_stand AND s.attivo_dal <= c.edizione)
  AND NOT EXISTS (SELECT 1 FROM n_stand s
                  WHERE s.codice = c.codice_stand AND s.attivo_dal <= c.edizione
                    AND EXISTS (SELECT 1 FROM core.padiglione p WHERE p.codice = s.padiglione)
                    AND s.posizione IN ('linea', 'angolo', 'penisola', 'isola'));

UPDATE n_contratto c SET motivo_scarto = 'stand_doppio'
WHERE motivo_scarto IS NULL
  AND EXISTS (SELECT 1 FROM n_contratto d
              WHERE d.edizione = c.edizione AND d.codice_stand = c.codice_stand AND d.motivo_scarto IS NULL
                AND (d.data_firma, d.id) < (c.data_firma, c.id));   -- vince il contratto firmato prima

-- A01 contratto 2024 senza id espositore: abbinato per ragione sociale, oppure scartato se non abbinato
INSERT INTO qualita.anomalia (codice, sorgente, riga_sorgente, chiave, descrizione, azione)
SELECT 'A01', 'ARCADE_Commerciale.xlsx', riga, id,
       CASE WHEN motivo_scarto = 'espositore'
            THEN 'Contratto senza id espositore e senza abbinamento in data/reference/abbinamento_contratti_2024.csv'
            ELSE format('Contratto senza id espositore: abbinato a %s per ragione sociale (%s)', id_espositore, metodo_abbinamento) END,
       CASE WHEN motivo_scarto = 'espositore' THEN 'scartata' ELSE 'corretta' END
FROM n_contratto WHERE senza_id;

-- A22 contratto non coerente con planimetria o con un altro contratto
INSERT INTO qualita.anomalia (codice, sorgente, riga_sorgente, chiave, descrizione, azione)
SELECT 'A22', 'ARCADE_Commerciale.xlsx', riga, id,
       CASE motivo_scarto
           WHEN 'espositore'   THEN format('Espositore "%s" non presente in anagrafica', id_espositore)
           WHEN 'stand'        THEN format('Stand %s inesistente o non ancora attivo nel %s', codice_stand, edizione)
           ELSE format('Stand %s gia'' venduto nel %s con un contratto firmato prima', codice_stand, edizione) END,
       'scartata'
FROM n_contratto WHERE motivo_scarto IS NOT NULL AND NOT (motivo_scarto = 'espositore' AND senza_id);

-- A22 importi non coerenti: righe != imponibile di listino, oppure imponibile != listino x (1 - sconto)
INSERT INTO qualita.anomalia (codice, sorgente, riga_sorgente, chiave, descrizione, azione)
SELECT 'A22', 'ARCADE_Commerciale.xlsx', riga, id,
       format('Importi non coerenti: righe %s, imponibile di listino %s, sconto %s, imponibile %s',
              somma_righe, imponibile_listino_eur, sconto_pct, imponibile_eur),
       'segnalata'
FROM n_contratto
WHERE abs(coalesce(somma_righe, 0) - imponibile_listino_eur) > 0.01
   OR abs(imponibile_listino_eur * (1 - sconto_pct) - imponibile_eur) > 0.01;

-- A02 pagamenti: nessun dato si corregge, lo stato (pagato, in ritardo, insoluto) si calcola nelle viste mart
INSERT INTO qualita.anomalia (codice, sorgente, riga_sorgente, chiave, descrizione, azione)
SELECT 'A02', 'ARCADE_Commerciale.xlsx', c.riga, c.id, x.descrizione, 'segnalata'
FROM n_contratto c
JOIN core.edizione e ON e.anno = c.edizione
CROSS JOIN LATERAL (VALUES
    (c.acconto_pagato_il IS NULL,
     'Acconto senza data di pagamento'),
    (c.saldo_pagato_il IS NULL,
     'Saldo senza data di pagamento'),
    (c.saldo_pagato_il > e.data_inizio,
     format('Saldo pagato il %s, dopo l''apertura della fiera: possibile registrazione cumulativa', c.saldo_pagato_il)),
    (c.acconto_pagato_il > c.saldo_pagato_il,
     'Acconto pagato dopo il saldo')
) AS x(vale, descrizione)
WHERE x.vale AND c.motivo_scarto IS NULL;
