-- Il riepilogo post-fiera per il portale (POR-10). Come le altre funzioni portale.* (R__92_portale.sql):
-- SECURITY DEFINER, filtrata sull'espositore della sessione, eseguibile solo dal ruolo arcade_portale.

CREATE OR REPLACE FUNCTION portale.riepilogo_espositore()
RETURNS TABLE (edizione smallint, id_espositore text, visite integer, visite_anno_prima integer,
               differenza_pct numeric, momento_data date, momento_ora integer, momento_visite integer,
               contatti_esportabili integer, prelazione boolean)
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = pg_catalog, pg_temp
AS $$
    SELECT v.edizione, v.id_espositore, v.visite, v.visite_anno_prima, v.differenza_pct,
           v.momento_data, v.momento_ora, v.momento_visite, v.contatti_esportabili, v.prelazione
    FROM mart.riepilogo_espositore v
    WHERE v.id_espositore = portale.espositore_sessione()
$$;
COMMENT ON FUNCTION portale.riepilogo_espositore() IS
    'Riepilogo post-fiera dell''espositore della sessione, una riga per edizione (POR-10)';

REVOKE EXECUTE ON FUNCTION portale.riepilogo_espositore() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION portale.riepilogo_espositore() TO arcade_portale;
