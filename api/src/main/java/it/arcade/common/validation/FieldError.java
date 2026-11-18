package it.arcade.common.validation;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Un campo non valido, come nello schema ErroreCampo del contratto: finisce nell'elenco "errori"
 * delle risposte 422, così il flusso Power Automate sa quale campo correggere.
 */
public record FieldError(@JsonProperty("campo") String field, @JsonProperty("messaggio") String message) {
}
