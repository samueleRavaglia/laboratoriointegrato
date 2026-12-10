package it.arcade.gates;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Le letture ai varchi nel database. La classificazione non è qui: la fa core.registra_lettura(),
 * la stessa funzione SQL del caricamento dai file (V5), così cruscotto e report contano allo stesso modo.
 *
 * <p>L'utenza arcade_api può solo eseguire la funzione e leggere varchi e letture
 * (db/permissions/R__91_api.sql): non scrive direttamente in core.ingresso.
 */
@Repository
public class GateReadingRepository {

    /** Valore di core.ingresso.sorgente per le letture arrivate in tempo reale (lo usa anche la regola A23). */
    static final String SOURCE_API = "api";

    private final JdbcClient jdbc;

    public GateReadingRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Set<String> gates() {
        return new HashSet<>(jdbc.sql("SELECT codice FROM core.varco").query(String.class).list());
    }

    public Set<Integer> editions() {
        return new HashSet<>(jdbc.sql("SELECT anno::int FROM core.edizione").query(Integer.class).list());
    }

    /**
     * Blocca, fino alla fine della transazione, i codici biglietto del blocco. Due chiamate con lo stesso codice
     * nello stesso momento (due tornelli, o un nuovo tentativo) aspettano l'una l'altra: la seconda vede
     * le letture della prima, quindi non registra doppioni e classifica nell'ordine giusto.
     *
     * <p>I blocchi si prendono tutti insieme e in ordine (ORDER BY): due chiamate con gli stessi codici
     * in ordine diverso non possono aspettarsi a vicenda all'infinito (deadlock).
     */
    public void lockTickets(List<String> ticketCodes) {
        jdbc.sql("""
                SELECT count(*) FROM (
                    SELECT pg_advisory_xact_lock(chiave)
                    FROM (SELECT DISTINCT hashtext(codice) AS chiave FROM unnest(ARRAY[:codici]::text[]) AS codice) c
                    ORDER BY chiave
                ) bloccati
                """)
                .param("codici", ticketCodes)
                .query(Long.class).single();
    }

    /** D-API-3: la stessa lettura (edizione, codice, varco, istante, esito) è già registrata, da qualsiasi sorgente. */
    public boolean alreadyRegistered(GateReading reading) {
        return jdbc.sql("""
                SELECT EXISTS (
                    SELECT 1 FROM core.ingresso
                    WHERE edizione = :edizione AND codice_biglietto = :codice AND varco = :varco
                      AND letto_il = :letto_il AND esito_varco = :esito)
                """)
                .param("edizione", reading.edition())
                .param("codice", reading.ticketCode())
                .param("varco", reading.gate())
                .param("letto_il", reading.readAt())
                .param("esito", reading.passed())
                .query(Boolean.class).single();
    }

    /** Classifica e registra la lettura con core.registra_lettura(): restituisce lo stato (valido, doppia_lettura…). */
    public String register(GateReading reading) {
        return jdbc.sql("""
                SELECT core.registra_lettura(CAST(:edizione AS smallint), :codice, :varco, :letto_il, :esito, :sorgente)
                """)
                .param("edizione", reading.edition())
                .param("codice", reading.ticketCode())
                .param("varco", reading.gate())
                .param("letto_il", reading.readAt())
                .param("esito", reading.passed())
                .param("sorgente", SOURCE_API)
                .query(String.class).single();
    }

    private static final DateTimeFormatter IT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /**
     * Tipo e validità dei biglietti di un'edizione, per codice, con una sola query (core.dettaglio_biglietto, V14).
     * I codici mai venduti non ci sono nella mappa. L'API non legge core.biglietto: esegue solo la funzione.
     */
    public Map<String, TicketInfo> ticketInfo(int edition, Collection<String> ticketCodes) {
        Map<String, TicketInfo> infos = new HashMap<>();
        if (ticketCodes.isEmpty()) {
            return infos;
        }
        jdbc.sql("""
                SELECT d.codice, d.tipo, d.nome_tipo, d.valido_il, d.persone
                FROM unnest(ARRAY[:codici]::text[]) AS c(codice)
                CROSS JOIN LATERAL core.dettaglio_biglietto(CAST(:edizione AS smallint), c.codice) AS d
                """)
                .param("edizione", edition)
                .param("codici", List.copyOf(ticketCodes))
                .query((rs, i) -> {
                    String type = rs.getString("tipo");
                    String name = rs.getString("nome_tipo");
                    LocalDate day = rs.getObject("valido_il", LocalDate.class);
                    return Map.entry(rs.getString("codice"), new TicketInfo(type, name != null ? name : type,
                            day != null ? day.format(IT_DATE) : "Tutti i giorni",
                            "ABB3".equals(type) ? "3 giorni" : "1 giorno",
                            rs.getInt("persone")));
                })
                .list()
                .forEach(e -> infos.put(e.getKey(), e.getValue()));
        return infos;
    }
}
