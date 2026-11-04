-- Tornelli: regole che riguardano il file intero o il varco. Le regole sulle singole letture
-- (A10 doppie letture, A11 codici falsi, A12 antipassback) sono in core.registra_lettura e girano in 03_transform.

-- A09 il fornitore 2025 scrive in UTC: conversione applicata a tutto il file (una riga, non 56.000)
INSERT INTO qualita.anomalia (codice, sorgente, chiave, descrizione, azione)
VALUES ('A09', 'tornelli_2025.csv', NULL,
        'Orari in UTC convertiti in Europe/Rome per tutto il file: senza conversione ogni ingresso risulta un''ora prima',
        'corretta');

-- Varco non presente in core.varco: la lettura non si puo' attribuire a un padiglione, si scarta
INSERT INTO qualita.anomalia (codice, sorgente, riga_sorgente, chiave, descrizione, azione)
SELECT 'A09', sorgente, riga, codice, format('Varco "%s" sconosciuto', varco), 'scartata'
FROM n_lettura l
WHERE NOT EXISTS (SELECT 1 FROM core.varco v WHERE v.codice = l.varco);
