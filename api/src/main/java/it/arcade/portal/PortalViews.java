package it.arcade.portal;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Le risposte dell'area espositori (schemi PortaleStand, VisiteStand, ConfrontoPadiglione, ContattiAggregati,
 * RiepilogoPostFiera).
 * Nessuna email e nessun dato di altri espositori: i numeri arrivano dalle funzioni portale.* (POR-08).
 */
public final class PortalViews {

    private PortalViews() {
    }

    public record MyStand(
            @JsonProperty("edizione") int edition,
            @JsonProperty("espositore") Exhibitor exhibitor,
            @JsonProperty("stand") Stand stand,
            @JsonProperty("con_scanner") boolean hasScanner) {
    }

    public record Exhibitor(
            @JsonProperty("codice") String code,
            @JsonProperty("ragione_sociale") String companyName) {
    }

    public record Stand(
            @JsonProperty("codice") String code,
            @JsonProperty("padiglione") String hall,
            @JsonProperty("mq") BigDecimal squareMeters,
            @JsonProperty("posizione") String position) {
    }

    /** Visite = scansioni, non persone uniche (A17). visite null = dato mancante, non zero (A15). */
    public record Visits(
            @JsonProperty("edizione") int edition,
            @JsonProperty("codice_stand") String standCode,
            @JsonProperty("con_scanner") boolean hasScanner,
            @JsonProperty("totale") Integer total,
            @JsonProperty("per_giorno") List<Day> byDay,
            @JsonProperty("per_ora") List<Hour> byHour) {
    }

    public record Day(
            @JsonProperty("data") LocalDate date,
            @JsonProperty("giorno_fiera") Integer fairDay,
            @JsonProperty("visite") Integer visits) {
    }

    public record Hour(
            @JsonProperty("data") LocalDate date,
            @JsonProperty("giorno_fiera") Integer fairDay,
            @JsonProperty("ora") int hour,
            @JsonProperty("visite") Integer visits) {
    }

    /** La media del padiglione è null se il campione è sotto min_stand_confronto: mai il dato di un singolo concorrente. */
    public record Comparison(
            @JsonProperty("edizione") int edition,
            @JsonProperty("padiglione") String hall,
            @JsonProperty("codice_stand") String standCode,
            @JsonProperty("per_ora") List<ComparisonHour> byHour) {
    }

    public record ComparisonHour(
            @JsonProperty("data") LocalDate date,
            @JsonProperty("giorno_fiera") Integer fairDay,
            @JsonProperty("ora") int hour,
            @JsonProperty("visite") Integer visits,
            @JsonProperty("media_padiglione") BigDecimal hallAverage,
            @JsonProperty("stand_nel_campione") int standsInSample) {
    }

    /** Solo numeri aggregati: esportabili = consenso sì e nessun minore (A18, A19); celle piccole oscurate (A20). */
    public record Contacts(
            @JsonProperty("edizione") int edition,
            @JsonProperty("codice_stand") String standCode,
            @JsonProperty("con_scanner") boolean hasScanner,
            @JsonProperty("raccolti") Integer collected,
            @JsonProperty("esportabili") Integer exportable,
            @JsonProperty("minori") Integer minors,
            @JsonProperty("senza_consenso") Integer withoutConsent,
            @JsonProperty("profilo") List<ProfileCell> profile) {
    }

    public record ProfileCell(
            @JsonProperty("dimensione") String dimension,
            @JsonProperty("valore") String value,
            @JsonProperty("contatti") Integer contacts,
            @JsonProperty("oscurato") boolean hidden) {
    }

    /** Riepilogo post-fiera (POR-10). null = dato mancante (stand senza scanner o nessun anno prima), mai zero. */
    public record Summary(
            @JsonProperty("edizione") int edition,
            @JsonProperty("visite") Integer visits,
            @JsonProperty("visite_anno_prima") Integer visitsPreviousYear,
            @JsonProperty("differenza_pct") BigDecimal differencePct,
            @JsonProperty("momento_migliore") BestMoment bestMoment,
            @JsonProperty("contatti_esportabili") Integer exportableContacts,
            @JsonProperty("rinnovo") Renewal renewal) {
    }

    public record BestMoment(
            @JsonProperty("data") LocalDate date,
            @JsonProperty("ora") int hour,
            @JsonProperty("visite") int visits) {
    }

    /** La scadenza della prelazione non è in core: resta null finché non la dà il back-office. */
    public record Renewal(
            @JsonProperty("prelazione") boolean rightOfFirstRefusal,
            @JsonProperty("scadenza_prelazione") LocalDate deadline) {
    }
}
