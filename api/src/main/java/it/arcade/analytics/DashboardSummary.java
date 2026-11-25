package it.arcade.analytics;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Risposta di GET /cruscotto/riepilogo (schema Riepilogo del contratto). I valori sono quelli delle viste mart:
 * l'arrotondamento della presenza stimata alle centinaia lo fa il cruscotto.
 */
public record DashboardSummary(
        @JsonProperty("edizione") int edition,
        @JsonProperty("data") LocalDate date,
        @JsonProperty("giorno_fiera") Integer fairDay,
        @JsonProperty("aggiornato_il") OffsetDateTime updatedAt,
        @JsonProperty("presenza_stimata") Presence presence,
        @JsonProperty("ingressi_oggi") Entries entries,
        @JsonProperty("padiglioni") List<Hall> halls,
        @JsonProperty("sicurezza") Security security) {

    public record Presence(
            @JsonProperty("valore") int value,
            @JsonProperty("istante") OffsetDateTime at,
            @JsonProperty("permanenza_minuti") Integer stayMinutes,
            @JsonProperty("confronto_anno_prima_pct") BigDecimal changeFromLastYearPct) {
    }

    public record Entries(
            @JsonProperty("valore") int value,
            @JsonProperty("confronto_anno_prima_pct") BigDecimal changeFromLastYearPct) {
    }

    public record Hall(
            @JsonProperty("codice") String code,
            @JsonProperty("nome") String name,
            @JsonProperty("presenza_stimata") int presence,
            @JsonProperty("ingressi_oggi") int entries,
            @JsonProperty("varchi") List<Gate> gates) {
    }

    public record Gate(
            @JsonProperty("codice") String code,
            @JsonProperty("ingressi_ultima_ora") int entriesLastHour,
            @JsonProperty("ultimo_passaggio_il") OffsetDateTime lastPassageAt,
            @JsonProperty("fermo") boolean stopped) {
    }

    public record Security(
            @JsonProperty("ora") int hour,
            @JsonProperty("antipassback") int antipassback,
            @JsonProperty("codice_sconosciuto") int unknownCode,
            @JsonProperty("respinto") int rejected) {
    }
}
