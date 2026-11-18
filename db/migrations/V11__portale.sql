-- V11: schema "portale", la seconda barriera dell'area espositori (POR-08, D8).
--
-- Le viste mart del portale (POR-12) hanno i dati di tutti gli espositori: servono anche a Power BI e calcolano
-- valori tra espositori (media del padiglione, celle oscurate sotto soglia). Lo schema portale espone le stesse
-- righe, ma solo quelle dell'espositore della sessione: le funzioni sono in db/permissions/R__92_portale.sql.
CREATE SCHEMA IF NOT EXISTS portale;
COMMENT ON SCHEMA portale IS
    'Area espositori: righe delle viste mart filtrate sull''espositore della sessione (POR-08). Nessun calcolo qui';
REVOKE ALL ON SCHEMA portale FROM PUBLIC;
