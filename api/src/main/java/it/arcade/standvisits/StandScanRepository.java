package it.arcade.standvisits;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Le scansioni allo stand nel database. La registrazione non è qui: la fa core.registra_scansione() (V13), che decide
 * visita, minore e contatto e salva l'email solo quando è permesso.
 *
 * <p>L'utenza arcade_api può solo eseguire la funzione e leggere stand, edizioni, contratti e province
 * (db/permissions/R__91_api.sql): non legge le scansioni e non vede le email.
 */
@Repository
public class StandScanRepository {

    /** Quello che la funzione restituisce: nuova = false se la scansione con quell'id era già stata ricevuta. */
    public record Registered(boolean created, String standCode, boolean minor, boolean contactRegistered) {
    }

    private final JdbcClient jdbc;

    public StandScanRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public boolean standExists(String standCode) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM core.stand WHERE codice = :codice)")
                .param("codice", standCode)
                .query(Boolean.class).single();
    }

    /** L'espositore che ha lo stand nell'edizione; vuoto se lo stand quell'anno non è venduto. */
    public Optional<String> exhibitor(int edition, String standCode) {
        return jdbc.sql("SELECT id_espositore FROM core.contratto WHERE edizione = :edizione AND codice_stand = :codice")
                .param("edizione", edition)
                .param("codice", standCode)
                .query(String.class).optional();
    }

    public Set<Integer> editions() {
        return new HashSet<>(jdbc.sql("SELECT anno::int FROM core.edizione").query(Integer.class).list());
    }

    public Set<String> provinces() {
        return new HashSet<>(jdbc.sql("SELECT sigla FROM core.provincia").query(String.class).list());
    }

    public Registered register(String standCode, StandScan scan) {
        return jdbc.sql("""
                SELECT nuova, codice_stand, minore, contatto_registrato
                FROM core.registra_scansione(CAST(:id AS uuid), CAST(:edizione AS smallint), CAST(:stand AS text),
                                             :scansionata_il, CAST(:biglietto AS text), CAST(:fascia AS text),
                                             CAST(:provincia AS text), :consenso, CAST(:email AS text),
                                             CAST(:interesse AS text))
                """)
                .param("id", scan.id().toString())
                .param("edizione", scan.edition())
                .param("stand", standCode)
                .param("scansionata_il", scan.scannedAt())
                .param("biglietto", scan.ticketCode())
                .param("fascia", scan.ageBand())
                .param("provincia", scan.province())
                .param("consenso", scan.consent())
                .param("email", scan.email())
                .param("interesse", scan.interest())
                .query((rs, row) -> new Registered(
                        rs.getBoolean("nuova"),
                        rs.getString("codice_stand"),
                        rs.getBoolean("minore"),
                        rs.getBoolean("contatto_registrato")))
                .single();
    }
}
