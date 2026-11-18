package it.arcade.gates;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonProperty;

import it.arcade.common.validation.FieldError;

/** Risposta di POST /varchi/letture (schema EsitoLetture). */
public record GateReadingsResult(
        @JsonProperty("ricevute") int received,
        @JsonProperty("registrate") int registered,
        @JsonProperty("gia_presenti") int alreadyPresent,
        @JsonProperty("per_stato") Map<String, Integer> byStatus,
        @JsonProperty("scarti") List<Rejected> rejected) {

    /** Una lettura non registrata perché non valida: la sua posizione nella lista e i campi sbagliati. */
    public record Rejected(@JsonProperty("indice") int index, @JsonProperty("errori") List<FieldError> errors) {
    }
}
