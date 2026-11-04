-- Biglietteria: regole di qualita' A05-A08. Nessuna riga sparisce in silenzio: ogni decisione va in qualita.anomalia.
--   corretta  = il biglietto entra con un valore deciso dalla regola (es. provincia ND)
--   segnalata = il biglietto entra com'e', ma il caso va mostrato al cliente
--   scartata  = il biglietto non entra in core

-- A05 provincia vuota -> ND (decodifica in data/reference/province.csv)
INSERT INTO qualita.anomalia (codice, sorgente, riga_sorgente, chiave, descrizione, azione)
SELECT 'A05', sorgente, riga, id_biglietto, 'Provincia vuota: registrata come ND', 'corretta'
FROM n_biglietto WHERE provincia_sorgente = '';

-- A05 grafia nuova, non ancora in data/reference/province.csv -> ND finche' non si aggiunge la riga
INSERT INTO qualita.anomalia (codice, sorgente, riga_sorgente, chiave, descrizione, azione)
SELECT 'A05', sorgente, riga, id_biglietto,
       format('Provincia "%s" non presente in data/reference/province.csv: registrata come ND', provincia_sorgente),
       'segnalata'
FROM n_biglietto WHERE provincia IS NULL;

-- A06 fascia d'eta' vuota -> ND, oppure valore sconosciuto -> ND
INSERT INTO qualita.anomalia (codice, sorgente, riga_sorgente, chiave, descrizione, azione)
SELECT 'A06', sorgente, riga, id_biglietto,
       CASE WHEN fascia_sorgente = '' THEN 'Fascia d''eta'' vuota: registrata come ND'
            ELSE format('Fascia d''eta'' "%s" sconosciuta: registrata come ND', fascia_sorgente) END,
       CASE WHEN fascia_sorgente = '' THEN 'corretta' ELSE 'segnalata' END
FROM n_biglietto WHERE fascia_eta IS NULL OR fascia_sorgente = '';

-- A07 codice sconto su biglietto gratuito: il codice traccia il canale, non lo sconto
INSERT INTO qualita.anomalia (codice, sorgente, riga_sorgente, chiave, descrizione, azione)
SELECT 'A07', sorgente, riga, id_biglietto,
       format('Codice sconto "%s" su biglietto gratuito: nei KPI conta il prezzo pagato', codice_sconto),
       'segnalata'
FROM n_biglietto WHERE prezzo_eur = 0 AND codice_sconto IS NOT NULL;

-- A08 nome del tipo biglietto non mappato in data/reference/tipi_biglietto.csv: senza tipo non si confronta, si scarta
INSERT INTO qualita.anomalia (codice, sorgente, riga_sorgente, chiave, descrizione, azione)
SELECT 'A08', sorgente, riga, id_biglietto,
       format('Tipo biglietto "%s" non presente in data/reference/tipi_biglietto.csv', tipo_sorgente),
       'scartata'
FROM n_biglietto WHERE tipo_biglietto IS NULL;
