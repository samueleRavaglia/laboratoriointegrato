package it.arcade.tickets;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * La scrittura di POST /biglietti su core.biglietto. L'utenza arcade_api può solo inserire
 * (db/permissions/R__91_api.sql): non legge i biglietti, non li modifica e non li cancella.
 */
@Repository
public class TicketRepository {

    /** Valore di core.biglietto.sorgente per i biglietti venduti dal sito. */
    static final String SOURCE = "sito";

    private final JdbcClient jdbc;

    public TicketRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(String code, String orderId, String type, LocalDate validOn, BigDecimal price, int people,
                       String ageBand) {
        jdbc.sql("""
                INSERT INTO core.biglietto (id, id_ordine, edizione, acquistato_il, canale, tipo_biglietto,
                                            giorno_valido, prezzo_eur, persone, fascia_eta, provincia, sorgente)
                VALUES (:codice, :ordine, :edizione, now(), 'Online', :tipo, :giorno, :prezzo, :persone, :fascia,
                        'ND', :sorgente)
                """)
                .param("codice", code)
                .param("ordine", orderId)
                .param("edizione", TicketCatalog.EDITION)
                .param("tipo", type)
                .param("giorno", validOn)
                .param("prezzo", price)
                .param("persone", people)
                .param("fascia", ageBand)
                .param("sorgente", SOURCE)
                .update();
    }
}
