-- V6: parametri delle definizioni KPI che il cliente deve confermare.
-- Stanno in una tabella e non dentro le viste: quando il cliente decide un valore si aggiorna una riga,
-- le viste mart non cambiano. deciso_il vuoto = proposta nostra, non ancora approvata.

CREATE TABLE core.parametro (
    chiave       text PRIMARY KEY,
    valore       numeric NOT NULL,
    unita        text    NOT NULL,
    descrizione  text    NOT NULL,
    deciso_il    date
);
COMMENT ON TABLE core.parametro IS 'Assunzioni dei KPI (docs/kpi/kpi-dictionary.md). deciso_il NULL = da confermare con il cliente';

INSERT INTO core.parametro (chiave, valore, unita, descrizione) VALUES
    ('permanenza_media', 240, 'minuti',
     'Quanto resta in fiera chi entra: i tornelli non registrano le uscite (STF-02). 240 e'' il valore che meglio '
     'riproduce la curva delle scansioni agli stand 2025 (correlazione 0,94; 120 min: 0,68; 360 min: 0,73)'),
    ('ora_apertura', 9, 'ora', 'Apertura dei padiglioni: primo ingresso alle 9:00'),
    ('ora_chiusura', 19, 'ora', 'Chiusura dei padiglioni: ultime scansioni agli stand nella fascia 18-19');
