-- Stand -> core.visita_stand_oraria, core.persona_contatto, core.contatto_stand.
-- Gira dopo 50_anagrafiche e 55_contratti: stand, espositori e contratti di questo caricamento sono gia' in core.
-- Si ricaricano da zero solo i file di questo caricamento (carica, F-17): le scansioni arrivate dall'API restano.

DELETE FROM core.visita_stand_oraria WHERE sorgente IN (SELECT sorgente FROM carica);
DELETE FROM core.contatto_stand WHERE sorgente IN (SELECT sorgente FROM carica);

INSERT INTO core.visita_stand_oraria (codice_stand, edizione, ora_inizio, scansioni, sorgente, riga_sorgente)
SELECT codice_stand, edizione, ora_inizio, scansioni, sorgente, riga
FROM n_visita
WHERE motivo_scarto IS NULL;

-- A21 l'email sta in una tabella a parte con accesso ristretto: una riga per persona, anche se ha lasciato
-- il contatto a piu' stand. Le persone gia' presenti (altri caricamenti, API) si riusano.
INSERT INTO core.persona_contatto (email)
SELECT DISTINCT email FROM n_contatto WHERE motivo_scarto IS NULL
ON CONFLICT (email) DO NOTHING;

INSERT INTO core.contatto_stand (id, codice_stand, edizione, id_espositore, id_persona, raccolto_il, fascia_eta,
                                 provincia, consenso_marketing, interesse, sorgente, riga_sorgente)
SELECT k.id, k.codice_stand, k.edizione, k.id_espositore, p.id, k.raccolto_il, coalesce(k.fascia_eta, 'ND'),
       coalesce(k.provincia, 'ND'), k.consenso_marketing, k.interesse, k.sorgente, k.riga
FROM n_contatto k
JOIN core.persona_contatto p ON p.email = k.email
WHERE k.motivo_scarto IS NULL;

-- A21 persone che hanno lasciato il contatto a piu' stand: ogni espositore vede solo il contatto del proprio stand.
-- La chiave e' l'id interno della persona, mai l'email.
INSERT INTO qualita.anomalia (codice, sorgente, chiave, descrizione, azione)
SELECT 'A21', k.sorgente, 'persona ' || k.id_persona,
       format('Stessa persona in %s contatti a %s stand diversi: ogni espositore vede solo il proprio', count(*), count(DISTINCT k.codice_stand)),
       'segnalata'
FROM core.contatto_stand k
WHERE k.sorgente IN (SELECT sorgente FROM carica)
GROUP BY k.sorgente, k.id_persona
HAVING count(DISTINCT k.codice_stand) > 1;

UPDATE qualita.caricamento c
SET righe_accettate = (SELECT count(*) FROM n_visita WHERE motivo_scarto IS NULL),
    righe_scartate  = (SELECT count(*) FROM n_visita WHERE motivo_scarto IS NOT NULL)
WHERE c.eseguito_il = now() AND c.sorgente = 'visite_stand_2025.csv';

UPDATE qualita.caricamento c
SET righe_accettate = (SELECT count(*) FROM n_contatto WHERE motivo_scarto IS NULL),
    righe_scartate  = (SELECT count(*) FROM n_contatto WHERE motivo_scarto IS NOT NULL)
WHERE c.eseguito_il = now() AND c.sorgente = 'contatti_stand_2025.csv';
