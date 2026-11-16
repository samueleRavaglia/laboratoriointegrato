-- Commerciale, contratti -> core.contratto, core.riga_contratto, core.pagamento.
-- Si ricaricano da zero solo i contratti storici del file: quelli arrivati da Power Apps (origine power_apps) restano.
-- Righe e pagamenti si cancellano con il contratto (ON DELETE CASCADE).

-- Solo se l'Excel e' in questo caricamento (F-17): un caricamento del solo 2026 non tocca i contratti 2024 e 2025.
DELETE FROM core.contratto
WHERE origine = 'storico' AND EXISTS (SELECT 1 FROM carica WHERE sorgente = 'ARCADE_Commerciale.xlsx');

INSERT INTO core.contratto (id, edizione, id_espositore, codice_stand, data_firma, imponibile_listino_eur, sconto_pct,
                            imponibile_eur, rinnovo, origine)
SELECT id, edizione, id_espositore, codice_stand, data_firma, imponibile_listino_eur, sconto_pct,
       imponibile_eur, rinnovo, 'storico'
FROM n_contratto WHERE motivo_scarto IS NULL;

INSERT INTO core.riga_contratto (id_contratto, riga, codice_voce, descrizione, quantita, prezzo_unitario_eur, importo_eur)
SELECT r.id_contratto, r.riga, r.codice_voce, r.descrizione, r.quantita, r.prezzo_unitario_eur, r.importo_eur
FROM n_riga r JOIN core.contratto c ON c.id = r.id_contratto;

INSERT INTO core.pagamento (id_contratto, tipo, scadenza, pagato_il)
SELECT id, 'acconto', acconto_scadenza, acconto_pagato_il FROM n_contratto WHERE motivo_scarto IS NULL
UNION ALL
SELECT id, 'saldo', saldo_scadenza, saldo_pagato_il FROM n_contratto WHERE motivo_scarto IS NULL;

UPDATE qualita.caricamento
SET righe_accettate = (SELECT count(*) FROM n_contratto WHERE motivo_scarto IS NULL),
    righe_scartate  = (SELECT count(*) FROM n_contratto WHERE motivo_scarto IS NOT NULL)
WHERE eseguito_il = now() AND sorgente = 'ARCADE_Commerciale.xlsx';
