package it.arcade.tickets;

import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Corpo di POST /biglietti. Nessun nome e nessuna email: al database non servono. */
public record TicketOrderRequest(@JsonProperty("biglietti") List<Item> tickets) {

    /** Un biglietto da emettere: il tipo e, per quelli di un solo giorno, il giorno scelto. */
    public record Item(@JsonProperty("tipo") String type, @JsonProperty("giorno") LocalDate day) {
    }
}
