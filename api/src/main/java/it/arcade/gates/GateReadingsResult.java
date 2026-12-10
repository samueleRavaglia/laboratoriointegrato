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
        @JsonProperty("scarti") List<Rejected> rejected,
        @JsonProperty("letture") List<Outcome> readings) {

    /** Compatibile con il codice esistente: senza dettagli per lettura. */
    public GateReadingsResult(int received, int registered, int alreadyPresent,
                              Map<String, Integer> byStatus, List<Rejected> rejected) {
        this(received, registered, alreadyPresent, byStatus, rejected, List.of());
    }

    /** Una lettura non registrata perché non valida: la sua posizione nella lista e i campi sbagliati. */
    public record Rejected(@JsonProperty("indice") int index, @JsonProperty("errori") List<FieldError> errors) {
    }

    /** Esito di una lettura registrata, con i dati del biglietto per la schermata dell'app. */
    public record Outcome(
            @JsonProperty("codice_biglietto") String ticketCode,
            @JsonProperty("stato") String status,
            @JsonProperty("tipo") String type,
            @JsonProperty("nome_tipo") String typeName,
            @JsonProperty("validita") String validity,
            @JsonProperty("durata") String duration,
            @JsonProperty("persone") Integer people) {

        static Outcome of(String ticketCode, String status, TicketInfo info) {
            return info == null
                    ? new Outcome(ticketCode, status, null, null, null, null, null)
                    : new Outcome(ticketCode, status, info.type(), info.typeName(), info.validity(),
                            info.duration(), info.people());
        }
    }
}
