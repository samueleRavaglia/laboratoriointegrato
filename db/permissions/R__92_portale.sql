-- Seconda barriera dell'area espositori (POR-08, D8): anche se un endpoint del portale dimenticasse il filtro
-- sull'espositore, il database restituisce solo le righe dell'espositore della sessione.
--
-- Come funziona
--   1. L'API apre una transazione, passa al ruolo arcade_portale (SET LOCAL ROLE) e scrive l'espositore preso dal
--      token in arcade.espositore (set_config(..., true): vale solo per quella transazione). Lo fa una sola classe,
--      it.arcade.access.ExhibitorScope.
--   2. arcade_portale non legge ne' mart ne' core: puo' solo chiamare le funzioni portale.*, che restituiscono le
--      righe della vista mart corrispondente con id_espositore = espositore della sessione. Senza espositore in
--      sessione: nessuna riga.
--
-- Perche' non la Row Level Security sulle tabelle core (come diceva D8)
--   Le viste mart calcolano anche valori tra espositori: la media del padiglione (confronto con gli altri stand)
--   e le celle sotto soglia oscurate. Filtrare le tabelle prima del calcolo darebbe a ogni espositore una "media"
--   fatta solo sul suo stand. Qui il filtro sta sulle righe in uscita, dopo il calcolo: il KPI resta uno solo
--   (in mart) e uguale per tutti.
--
-- Perche' funzioni e non viste sopra le viste mart
--   Le viste mart si ricreano con DROP VIEW ... CASCADE quando cambia il loro file: una vista costruita sopra
--   sparirebbe in silenzio. Il corpo di una funzione LANGUAGE sql scritto come testo non crea dipendenze, quindi
--   le funzioni restano; se una vista cambia colonne, t010 e i test dell'API se ne accorgono.
--
-- Ripetibile: il ruolo si crea solo se manca, le funzioni con CREATE OR REPLACE.

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'arcade_portale') THEN
        CREATE ROLE arcade_portale NOLOGIN;
    END IF;
END $$;
COMMENT ON ROLE arcade_portale IS
    'Letture dell''area espositori (POR-08): solo le funzioni portale.*, filtrate sull''espositore della sessione';

GRANT USAGE ON SCHEMA portale TO arcade_portale;

-- L'espositore della transazione; NULL se non e' stato impostato (allora le funzioni non restituiscono righe).
CREATE OR REPLACE FUNCTION portale.espositore_sessione() RETURNS text
LANGUAGE sql STABLE
AS $$ SELECT nullif(current_setting('arcade.espositore', true), '') $$;

CREATE OR REPLACE FUNCTION portale.visite_stand_oraria()
RETURNS TABLE (edizione smallint, codice_stand text, padiglione text, id_espositore text, data date,
               giorno_fiera smallint, ora integer, ora_inizio timestamptz, con_scanner boolean, visite integer)
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = pg_catalog, pg_temp
AS $$
    SELECT v.edizione, v.codice_stand, v.padiglione, v.id_espositore, v.data,
           v.giorno_fiera, v.ora, v.ora_inizio, v.con_scanner, v.visite
    FROM mart.visite_stand_oraria v
    WHERE v.id_espositore = portale.espositore_sessione()
$$;

CREATE OR REPLACE FUNCTION portale.confronto_padiglione_stand()
RETURNS TABLE (edizione smallint, padiglione text, codice_stand text, id_espositore text, data date,
               giorno_fiera smallint, ora integer, visite integer, stand_nel_campione bigint, media_padiglione numeric)
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = pg_catalog, pg_temp
AS $$
    SELECT v.edizione, v.padiglione, v.codice_stand, v.id_espositore, v.data,
           v.giorno_fiera, v.ora, v.visite, v.stand_nel_campione, v.media_padiglione
    FROM mart.confronto_padiglione_stand v
    WHERE v.id_espositore = portale.espositore_sessione()
$$;

CREATE OR REPLACE FUNCTION portale.contatti_stand()
RETURNS TABLE (edizione smallint, codice_stand text, padiglione text, id_espositore text, con_scanner boolean,
               contatti_raccolti bigint, contatti_esportabili bigint, contatti_minori bigint,
               contatti_senza_consenso bigint)
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = pg_catalog, pg_temp
AS $$
    SELECT v.edizione, v.codice_stand, v.padiglione, v.id_espositore, v.con_scanner,
           v.contatti_raccolti, v.contatti_esportabili, v.contatti_minori, v.contatti_senza_consenso
    FROM mart.contatti_stand v
    WHERE v.id_espositore = portale.espositore_sessione()
$$;

CREATE OR REPLACE FUNCTION portale.contatti_stand_profilo()
RETURNS TABLE (edizione smallint, codice_stand text, padiglione text, id_espositore text, dimensione text,
               valore text, contatti numeric, oscurato boolean)
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = pg_catalog, pg_temp
AS $$
    SELECT v.edizione, v.codice_stand, v.padiglione, v.id_espositore, v.dimensione,
           v.valore, v.contatti, v.oscurato
    FROM mart.contatti_stand_profilo v
    WHERE v.id_espositore = portale.espositore_sessione()
$$;

-- Le funzioni le esegue solo arcade_portale (e il proprietario). In PostgreSQL una funzione e' eseguibile da tutti
-- finche' non si toglie EXECUTE a PUBLIC: con SECURITY DEFINER sarebbe una porta su mart per chiunque.
DO $$
DECLARE
    f text;
BEGIN
    FOREACH f IN ARRAY ARRAY['portale.espositore_sessione()', 'portale.visite_stand_oraria()',
                             'portale.confronto_padiglione_stand()', 'portale.contatti_stand()',
                             'portale.contatti_stand_profilo()'] LOOP
        EXECUTE format('REVOKE EXECUTE ON FUNCTION %s FROM PUBLIC', f);
        EXECUTE format('GRANT EXECUTE ON FUNCTION %s TO arcade_portale', f);
    END LOOP;
END $$;
