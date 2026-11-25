package it.arcade.analytics;

import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Risposta di GET /cruscotto/ingressi-orari (schema IngressiOrari): oggi e lo stesso giorno di fiera dell'anno prima. */
public record HourlyEntries(
        @JsonProperty("data") LocalDate date,
        @JsonProperty("data_confronto") LocalDate comparisonDate,
        @JsonProperty("ore") List<Hour> hours) {

    /** oggi = null per le ore non ancora iniziate; anno_prima = null se l'anno prima non ha quel giorno di fiera. */
    public record Hour(
            @JsonProperty("ora") int hour,
            @JsonProperty("oggi") Integer today,
            @JsonProperty("anno_prima") Integer lastYear,
            @JsonProperty("completa") boolean complete) {
    }
}
