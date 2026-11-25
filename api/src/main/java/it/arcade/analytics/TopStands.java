package it.arcade.analytics;

import java.time.OffsetDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Risposta di GET /cruscotto/stand (schema StandPiuVisitati). Visite (scansioni), non visitatori unici (A17). */
public record TopStands(
        @JsonProperty("finestra_minuti") int windowMinutes,
        @JsonProperty("aggiornato_il") OffsetDateTime updatedAt,
        @JsonProperty("stand") List<Stand> stands) {

    public record Stand(
            @JsonProperty("codice") String code,
            @JsonProperty("padiglione") String hall,
            @JsonProperty("visite") int visits) {
    }
}
