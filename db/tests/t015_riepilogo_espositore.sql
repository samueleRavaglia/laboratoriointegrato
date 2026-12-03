-- t015: riepilogo post-fiera (POR-10). Dati sintetici.
-- RPA: 2025 con 40 visite, 2026 con 50 (+25 %), ora migliore il 18/12/2026 alle 11 (30). RPB: solo 2025, senza scanner.
DO $$
DECLARE
    r record;
BEGIN
    INSERT INTO core.espositore (id, ragione_sociale) VALUES ('RPA', 'Riepilogo A'), ('RPB', 'Riepilogo B');
    INSERT INTO core.stand (codice, padiglione, mq, posizione, attivo_dal)
    VALUES ('RP1', 'P1', 16, 'linea', 2025), ('RP2', 'P1', 16, 'linea', 2025);
    INSERT INTO core.contratto (id, edizione, id_espositore, codice_stand, data_firma, imponibile_listino_eur,
                                sconto_pct, imponibile_eur, rinnovo, origine)
    VALUES ('RPK1', 2025, 'RPA', 'RP1', '2025-06-01', 3000, 0, 3000, false, 'storico'),
           ('RPK2', 2026, 'RPA', 'RP1', '2026-06-01', 3000, 0, 3000, true, 'power_apps'),
           ('RPK3', 2025, 'RPB', 'RP2', '2025-06-01', 3000, 0, 3000, false, 'storico');
    INSERT INTO core.visita_stand_oraria (codice_stand, edizione, ora_inizio, scansioni, sorgente)
    VALUES ('RP1', 2025, '2025-12-19 10:00+01', 40, 'test'),
           ('RP1', 2026, '2026-12-18 10:00+01', 20, 'test'),
           ('RP1', 2026, '2026-12-18 11:00+01', 30, 'test');

    SELECT * INTO r FROM mart.riepilogo_espositore WHERE id_espositore = 'RPA' AND edizione = 2026;
    IF r.visite <> 50 OR r.visite_anno_prima <> 40 OR r.differenza_pct <> 25.0
       OR r.momento_ora <> 11 OR r.momento_visite <> 30 OR NOT r.prelazione THEN
        RAISE EXCEPTION 'riepilogo 2026 di RPA errato: %', r;
    END IF;

    SELECT * INTO r FROM mart.riepilogo_espositore WHERE id_espositore = 'RPA' AND edizione = 2025;
    IF r.prelazione THEN
        RAISE EXCEPTION 'chi ha gia'' il contratto successivo non ha una prelazione da esercitare: %', r;
    END IF;

    -- senza scanner: NULL, mai zero (A16)
    SELECT * INTO r FROM mart.riepilogo_espositore WHERE id_espositore = 'RPB' AND edizione = 2025;
    IF r.visite IS NOT NULL OR r.differenza_pct IS NOT NULL OR r.momento_ora IS NOT NULL THEN
        RAISE EXCEPTION 'senza scanner il riepilogo deve restare vuoto: %', r;
    END IF;

    -- il ruolo del portale legge solo la funzione, filtrata sull'espositore della sessione
    PERFORM set_config('arcade.espositore', 'RPB', true);
    IF EXISTS (SELECT 1 FROM portale.riepilogo_espositore() WHERE id_espositore <> 'RPB') THEN
        RAISE EXCEPTION 'il portale vede il riepilogo di un altro espositore';
    END IF;
    PERFORM set_config('arcade.espositore', '', true);
    IF EXISTS (SELECT 1 FROM portale.riepilogo_espositore()) THEN
        RAISE EXCEPTION 'senza espositore in sessione non deve uscire nessuna riga';
    END IF;
    IF has_table_privilege('arcade_portale', 'mart.riepilogo_espositore', 'SELECT') THEN
        RAISE EXCEPTION 'arcade_portale non deve leggere la vista mart';
    END IF;
END $$;
