-- Lo stand dell'espositore collegato (POR-07), per GET /portale/stand e per scegliere l'edizione da mostrare.
-- Come le altre funzioni portale.* (R__92_portale.sql): SECURITY DEFINER, filtrata sull'espositore della sessione,
-- eseguibile solo dal ruolo arcade_portale. Nessun dato di altri espositori, nessun dato personale.

CREATE OR REPLACE FUNCTION portale.stand_espositore()
RETURNS TABLE (edizione smallint, codice_stand text, padiglione text, mq numeric, posizione text, con_scanner boolean)
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = pg_catalog, pg_temp
AS $$
    SELECT c.edizione, c.codice_stand, s.padiglione, s.mq, s.posizione,
           -- stessa regola delle viste mart: lo stand ha lo scanner se ha almeno una visita o un contatto
           EXISTS (SELECT 1 FROM core.visita_stand_oraria v WHERE v.edizione = c.edizione AND v.codice_stand = c.codice_stand)
           OR EXISTS (SELECT 1 FROM core.contatto_stand k WHERE k.edizione = c.edizione AND k.codice_stand = c.codice_stand)
    FROM core.contratto c
    JOIN core.stand s ON s.codice = c.codice_stand
    WHERE c.id_espositore = portale.espositore_sessione()
$$;
COMMENT ON FUNCTION portale.stand_espositore() IS
    'Stand dell''espositore della sessione per edizione, con padiglione, m2, posizione e presenza dello scanner (A16)';

REVOKE EXECUTE ON FUNCTION portale.stand_espositore() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION portale.stand_espositore() TO arcade_portale;
