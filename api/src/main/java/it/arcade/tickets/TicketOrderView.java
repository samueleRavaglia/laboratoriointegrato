package it.arcade.tickets;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Risposta di POST /biglietti: i codici da mettere nel QR. */
public record TicketOrderView(@JsonProperty("id_ordine") String orderId,
                              @JsonProperty("totale_eur") BigDecimal total,
                              @JsonProperty("biglietti") List<Ticket> tickets) {

    public record Ticket(@JsonProperty("codice") String code,
                         @JsonProperty("tipo") String type,
                         @JsonProperty("giorno_valido") LocalDate validOn,
                         @JsonProperty("prezzo_eur") BigDecimal price) {
    }
}
