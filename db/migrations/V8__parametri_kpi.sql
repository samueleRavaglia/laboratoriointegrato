-- V8: parametri dei KPI commerciali e del portale (docs/kpi/kpi-dictionary.md, "Parametri").
-- Sono scelte ancora aperte col cliente: valori iniziali proposti da noi, deciso_il vuoto.
-- Le viste mart li leggono da qui; quando il cliente decide si aggiorna la riga, non la vista.

INSERT INTO core.parametro (chiave, valore, unita, descrizione) VALUES
    ('mq_non_vendibili_p2', 0, 'm2',
     'm2 di P2 occupati da palco e area tornei, esclusi dallo spazio vendibile (A04, domanda 3). '
     '0 = nessuna riduzione finche'' il cliente non risponde'),
    ('costo_contatto_denominatore', 1, 'codice',
     'Denominatore del costo per contatto (domanda 4): 1 = contatti raccolti, 2 = contatti esportabili, 3 = visite'),
    ('giorni_insoluto', 30, 'giorni',
     'Giorni dopo la scadenza oltre i quali un pagamento non incassato e'' insoluto e non piu'' in ritardo (domanda 6)'),
    ('soglia_celle_minima', 10, 'persone',
     'Statistiche sul pubblico nel portale: celle con meno persone oscurate (A20)'),
    ('min_stand_confronto', 5, 'stand',
     'Confronto con la media del padiglione: sotto questo numero di stand la media non si mostra');
