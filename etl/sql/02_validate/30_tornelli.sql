-- Tornelli: regole che riguardano il file intero o il varco. Le regole sulle singole letture
-- (A10 doppie letture, A11 codici falsi, A12 antipassback) sono in core.registra_lettura e girano in 03_transform.

-- A09 il fornitore B (2025, 2026) scrive in UTC: conversione applicata a tutto il file (una riga, non 56.000)
INSERT INTO qualita.anomalia (codice, sorgente, chiave, descrizione, azione)
SELECT 'A09', sorgente, NULL,
       'Orari in UTC convertiti in Europe/Rome per tutto il file: senza conversione ogni ingresso risulta un''ora prima',
       'corretta'
FROM carica WHERE sorgente IN ('tornelli_2025.csv', 'tornelli_2026.csv');

-- Varco non presente in core.varco: la lettura non si puo' attribuire a un padiglione, si scarta
INSERT INTO qualita.anomalia (codice, sorgente, riga_sorgente, chiave, descrizione, azione)
SELECT 'A09', sorgente, riga, codice, format('Varco "%s" sconosciuto', varco), 'scartata'
FROM n_lettura l
WHERE NOT EXISTS (SELECT 1 FROM core.varco v WHERE v.codice = l.varco);

-- A23 lettura del file gia' arrivata in tempo reale dall'API (F-17): stessa edizione, codice, varco, istante ed esito.
-- Durante la fiera le letture arrivano da POST /api/varchi/letture (sorgente 'api'); se poi il fornitore manda il file,
-- le stesse letture non si registrano due volte. Entrano solo quelle che l'API non ha ricevuto.
ALTER TABLE n_lettura ADD COLUMN gia_da_api boolean NOT NULL DEFAULT false;
UPDATE n_lettura l SET gia_da_api = true
WHERE EXISTS (SELECT 1 FROM core.ingresso i
              WHERE i.sorgente = 'api' AND i.edizione = l.edizione AND i.codice_biglietto = l.codice
                AND i.varco = l.varco AND i.letto_il = l.letto_il AND i.esito_varco = l.esito);

INSERT INTO qualita.anomalia (codice, sorgente, riga_sorgente, chiave, descrizione, azione)
SELECT 'A23', sorgente, riga, codice, 'Lettura gia'' registrata in tempo reale dall''API: non si conta due volte', 'scartata'
FROM n_lettura WHERE gia_da_api;
