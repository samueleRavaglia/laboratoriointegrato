CREATE OR REPLACE FUNCTION core.dettaglio_biglietto(p_edizione smallint, p_codice text)
RETURNS TABLE (codice text, tipo text, nome_tipo text, valido_il date, persone smallint)
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = pg_catalog, pg_temp AS $$
    SELECT b.id, b.tipo_biglietto, n.nome_sorgente, b.giorno_valido, b.persone
    FROM core.biglietto b
    LEFT JOIN LATERAL (
        SELECT nt.nome_sorgente FROM core.tipo_biglietto_nome nt
        WHERE nt.edizione = b.edizione AND nt.codice = b.tipo_biglietto
        ORDER BY nt.nome_sorgente LIMIT 1
    ) n ON true
    WHERE b.edizione = p_edizione AND b.id = p_codice
$$;
REVOKE EXECUTE ON FUNCTION core.dettaglio_biglietto(smallint, text) FROM PUBLIC;
