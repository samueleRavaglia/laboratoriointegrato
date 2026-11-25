-- Stand: regole di qualita' A14-A19, A21 e A24. Nessuna riga sparisce in silenzio: ogni decisione va in qualita.anomalia.
-- Stand e contratti si cercano anche nel commerciale di questo stesso caricamento (n_stand, n_contratto): su un
-- database vuoto core e' ancora vuoto, perche' 03_transform/50 e 55 scrivono solo dopo questo passo.
-- Le email non finiscono mai nelle anomalie: la chiave e' l'id del contatto.

CREATE TEMP TABLE n_contratto_noto AS
SELECT edizione, codice_stand, id_espositore FROM core.contratto
UNION
SELECT edizione, codice_stand, id_espositore FROM n_contratto WHERE motivo_scarto IS NULL;

-- --- visite ---------------------------------------------------------------------------------------

-- A14 scansioni fuori dall'orario di apertura (la riga delle 08:00 da 912 scansioni: un test in allestimento)
UPDATE n_visita v SET motivo_scarto = 'fuori_orario'
FROM (SELECT max(valore) FILTER (WHERE chiave = 'ora_apertura') AS apertura,
             max(valore) FILTER (WHERE chiave = 'ora_chiusura') AS chiusura
      FROM core.parametro) p
WHERE v.ora < p.apertura OR v.ora >= p.chiusura;

-- A24 visite di uno stand senza contratto in quell'edizione: non c'e' un espositore a cui mostrarle
UPDATE n_visita v SET motivo_scarto = 'senza_contratto'
WHERE motivo_scarto IS NULL
  AND NOT EXISTS (SELECT 1 FROM n_contratto_noto c WHERE c.edizione = v.edizione AND c.codice_stand = v.codice_stand);

-- A24 stessa ora dello stesso stand due volte: vale la prima riga del file
UPDATE n_visita v SET motivo_scarto = 'doppia'
WHERE motivo_scarto IS NULL
  AND EXISTS (SELECT 1 FROM n_visita d WHERE d.codice_stand = v.codice_stand AND d.ora_inizio = v.ora_inizio
                                         AND d.motivo_scarto IS NULL AND d.riga < v.riga);

INSERT INTO qualita.anomalia (codice, sorgente, riga_sorgente, chiave, descrizione, azione)
SELECT CASE motivo_scarto WHEN 'fuori_orario' THEN 'A14' ELSE 'A24' END, sorgente, riga, codice_stand,
       CASE motivo_scarto
           WHEN 'fuori_orario'    THEN format('%s scansioni alle %s:00 del %s, fuori dall''orario di apertura', scansioni, ora, data)
           WHEN 'senza_contratto' THEN format('Stand %s senza contratto nel %s', codice_stand, edizione)
           ELSE format('Fascia delle %s:00 del %s gia'' presente per lo stand %s', ora, data, codice_stand) END,
       'scartata'
FROM n_visita WHERE motivo_scarto IS NOT NULL;

-- A15 fasce orarie mancanti: un'ora assente e' "dato mancante", non zero (scanner spento o nessuna visita?)
INSERT INTO qualita.anomalia (codice, sorgente, chiave, descrizione, azione)
SELECT 'A15', 'visite_stand_2025.csv', v.codice_stand,
       format('%s fasce orarie su %s: le ore assenti sono dato mancante, non zero', count(*), attese.fasce),
       'segnalata'
FROM n_visita v
CROSS JOIN (SELECT count(*) * ((SELECT max(valore) FILTER (WHERE chiave = 'ora_chiusura')
                                      - max(valore) FILTER (WHERE chiave = 'ora_apertura') FROM core.parametro)) AS fasce
            FROM core.data WHERE edizione = 2025) attese
WHERE v.motivo_scarto IS NULL
GROUP BY v.codice_stand, attese.fasce
HAVING count(*) < attese.fasce;

-- A16 stand venduti senza nessun dato dello scanner: nel portale quell'espositore non avra' visite
-- (solo se il file delle visite e' in questo caricamento, altrimenti sembrerebbero tutti senza scanner)
INSERT INTO qualita.anomalia (codice, sorgente, chiave, descrizione, azione)
SELECT 'A16', 'visite_stand_2025.csv', c.codice_stand,
       format('Stand venduto a %s senza dati dello scanner nel %s', c.id_espositore, c.edizione), 'segnalata'
FROM n_contratto_noto c
WHERE c.edizione = 2025
  AND EXISTS (SELECT 1 FROM carica WHERE sorgente = 'visite_stand_2025.csv')
  AND NOT EXISTS (SELECT 1 FROM n_visita v WHERE v.codice_stand = c.codice_stand AND v.motivo_scarto IS NULL);

-- --- contatti -------------------------------------------------------------------------------------

-- A24 contatto attribuito a uno stand o a un espositore che non corrisponde a nessun contratto dell'edizione
UPDATE n_contatto k SET motivo_scarto = 'senza_contratto'
WHERE NOT EXISTS (SELECT 1 FROM n_contratto_noto c
                  WHERE c.edizione = k.edizione AND c.codice_stand = k.codice_stand AND c.id_espositore = k.id_espositore);

-- A21 senza un'email valida il contatto non identifica nessuno: non si puo' esportare ne' tutelare
UPDATE n_contatto k SET motivo_scarto = 'email'
WHERE motivo_scarto IS NULL AND k.email !~ '^[^@[:space:]]+@[^@[:space:]]+$';

-- A24 stesso id contatto due volte: vale la prima riga
UPDATE n_contatto k SET motivo_scarto = 'doppio'
WHERE motivo_scarto IS NULL
  AND EXISTS (SELECT 1 FROM n_contatto d WHERE d.id = k.id AND d.motivo_scarto IS NULL AND d.riga < k.riga);

INSERT INTO qualita.anomalia (codice, sorgente, riga_sorgente, chiave, descrizione, azione)
SELECT CASE motivo_scarto WHEN 'email' THEN 'A21' ELSE 'A24' END, sorgente, riga, id,
       CASE motivo_scarto
           WHEN 'senza_contratto' THEN format('Stand %s ed espositore %s senza un contratto comune nel %s', codice_stand, id_espositore, edizione)
           WHEN 'email'           THEN 'Email mancante o non valida: il contatto non identifica una persona'
           ELSE 'Id contatto gia'' presente in una riga precedente' END,
       'scartata'
FROM n_contatto WHERE motivo_scarto IS NOT NULL;

-- A19 consenso vuoto -> no. Qualsiasi valore diverso da SI e NO e' un no, ma va mostrato
INSERT INTO qualita.anomalia (codice, sorgente, riga_sorgente, chiave, descrizione, azione)
SELECT 'A19', sorgente, riga, id,
       CASE WHEN consenso_sorgente = '' THEN 'Consenso marketing vuoto: registrato come no'
            ELSE format('Consenso marketing "%s" non previsto: registrato come no', consenso_sorgente) END,
       CASE WHEN consenso_sorgente = '' THEN 'corretta' ELSE 'segnalata' END
FROM n_contatto
WHERE motivo_scarto IS NULL AND upper(btrim(consenso_sorgente)) NOT IN ('SI', 'NO');

-- A18 minore con consenso: il contatto resta nelle statistiche ma non si esporta mai all'espositore
INSERT INTO qualita.anomalia (codice, sorgente, riga_sorgente, chiave, descrizione, azione)
SELECT 'A18', sorgente, riga, id,
       format('Contatto di un minore (%s) con consenso marketing: mai esportato all''espositore', fascia_eta), 'segnalata'
FROM n_contatto
WHERE motivo_scarto IS NULL AND minore AND consenso_marketing;

-- A05, A06 provincia e fascia d'eta': stesse decodifiche della biglietteria
INSERT INTO qualita.anomalia (codice, sorgente, riga_sorgente, chiave, descrizione, azione)
SELECT 'A05', sorgente, riga, id,
       CASE WHEN provincia_sorgente = '' THEN 'Provincia vuota: registrata come ND'
            ELSE format('Provincia "%s" non presente in data/reference/province.csv: registrata come ND', provincia_sorgente) END,
       CASE WHEN provincia_sorgente = '' THEN 'corretta' ELSE 'segnalata' END
FROM n_contatto WHERE motivo_scarto IS NULL AND (provincia IS NULL OR provincia_sorgente = '');

INSERT INTO qualita.anomalia (codice, sorgente, riga_sorgente, chiave, descrizione, azione)
SELECT 'A06', sorgente, riga, id,
       CASE WHEN fascia_sorgente = '' THEN 'Fascia d''eta'' vuota: registrata come ND'
            ELSE format('Fascia d''eta'' "%s" sconosciuta: registrata come ND', fascia_sorgente) END,
       CASE WHEN fascia_sorgente = '' THEN 'corretta' ELSE 'segnalata' END
FROM n_contatto WHERE motivo_scarto IS NULL AND (fascia_eta IS NULL OR fascia_sorgente = '');
