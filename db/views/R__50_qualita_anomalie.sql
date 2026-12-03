-- Anomalie dei dati contate per codice (STF-09): la pagina qualita' dello staff mostra che sono state gestite.
-- Solo conteggi: da qualita.anomalia non escono ne' chiave ne' riga_sorgente, e nemmeno le descrizioni delle
-- singole righe (alcune contengono codici espositore): la descrizione e' quella del codice, dal catalogo qui sotto
-- (docs/analisi-dati.md, etl/quality-rules).
-- L'edizione si ricava dal nome del file (tornelli_2025.csv); commerciale e letture in tempo reale non ne hanno una.

DROP VIEW IF EXISTS mart.qualita_anomalie CASCADE;
CREATE VIEW mart.qualita_anomalie AS
WITH catalogo (codice, descrizione) AS (
    VALUES ('A01', 'Contratto senza id espositore: abbinato per ragione sociale'),
           ('A02', 'Pagamenti incompleti o con date incoerenti'),
           ('A03', 'Listino storico mancante: ricostruito dalle righe dei contratti'),
           ('A05', 'Provincia vuota o scritta in modi diversi'),
           ('A06', 'Fascia d''età del titolare mancante'),
           ('A07', 'Codice sconto che non cambia il prezzo'),
           ('A08', 'Tipo di biglietto non riconosciuto'),
           ('A09', 'Orari in UTC convertiti in ora italiana (tutto il file)'),
           ('A10', 'Doppia lettura dello stesso codice entro 10 secondi'),
           ('A11', 'Codice mai venduto: biglietto falso o di prova'),
           ('A12', 'Respinto dopo un ingresso riuscito (antipassback)'),
           ('A13', 'Family usato da più persone del previsto'),
           ('A14', 'Visite fuori dall''orario di apertura'),
           ('A15', 'Ore mancanti nei dati dello scanner'),
           ('A16', 'Stand venduto senza dati dello scanner'),
           ('A18', 'Contatto di un minore: mai passato all''espositore'),
           ('A19', 'Consenso marketing vuoto: vale come no'),
           ('A21', 'Email del visitatore: ripetuta a più stand o non valida'),
           ('A22', 'Contratto non coerente con la planimetria o con gli importi'),
           ('A23', 'Lettura già registrata in tempo reale: non si conta due volte'),
           ('A24', 'Riga di stand doppia o senza un contratto')
)
SELECT substring(a.sorgente FROM '_([0-9]{4})\.')::int          AS edizione,
       a.sorgente,
       a.codice,
       a.azione,
       coalesce(c.descrizione, 'Anomalia non ancora descritta') AS descrizione,
       count(*)::int                                            AS righe
FROM qualita.anomalia a
LEFT JOIN catalogo c ON c.codice = a.codice
GROUP BY a.sorgente, a.codice, a.azione, c.descrizione;
COMMENT ON VIEW mart.qualita_anomalie IS
    'Righe anomale per sorgente, codice e azione (STF-09). Solo conteggi, nessun dato di riga';
