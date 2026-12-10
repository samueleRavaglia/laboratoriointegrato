package it.arcade.tickets;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import it.arcade.common.validation.FieldError;

/**
 * I biglietti 2026 in vendita sul sito e le regole di POST /biglietti. Il prezzo lo decide il server, mai il
 * browser. Prezzi: quelli pieni del 2025, da confermare per il 2026 (gli stessi della pagina Biglietti).
 * STAMPA non si compra. Senza dipendenze: si prova senza Spring.
 */
public final class TicketCatalog {

    static final int EDITION = 2026;
    static final int MAX_TICKETS = 70;
    static final List<LocalDate> DAYS = List.of(
            LocalDate.of(2026, 12, 18), LocalDate.of(2026, 12, 19), LocalDate.of(2026, 12, 20));

    /** @param ageBand fascia d'età scritta nel database: si conosce solo quando la dice il tipo, altrimenti ND */
    record Kind(BigDecimal price, int people, String ageBand, boolean allDays, LocalDate fixedDay) {
    }

    static final Map<String, Kind> KINDS = Map.of(
            "INTERO", kind(22, 1, "ND"),
            "ABB3", new Kind(BigDecimal.valueOf(49), 1, "ND", true, null),
            "VIP", kind(89, 1, "ND"),
            "BUSINESS", new Kind(BigDecimal.valueOf(35), 1, "ND", false, DAYS.getFirst()),
            "FAMILY", kind(60, 4, "famiglia"),
            "RIDOTTO", kind(16, 1, "8-13"),
            "U8", kind(0, 1, "0-7"));

    private TicketCatalog() {
    }

    private static Kind kind(int price, int people, String ageBand) {
        return new Kind(BigDecimal.valueOf(price), people, ageBand, false, null);
    }

    public static List<FieldError> validate(TicketOrderRequest request) {
        List<TicketOrderRequest.Item> tickets = request == null ? null : request.tickets();
        if (tickets == null || tickets.isEmpty()) {
            return List.of(new FieldError("biglietti", "Serve almeno un biglietto"));
        }
        if (tickets.size() > MAX_TICKETS) {
            return List.of(new FieldError("biglietti", "Al massimo " + MAX_TICKETS + " biglietti per ordine"));
        }
        List<FieldError> errors = new ArrayList<>();
        for (int i = 0; i < tickets.size(); i++) {
            String field = "biglietti[" + i + "].";
            TicketOrderRequest.Item item = tickets.get(i);
            Kind kind = item == null || item.type() == null ? null : KINDS.get(item.type());
            if (kind == null) {
                errors.add(new FieldError(field + "tipo", "Tipo di biglietto non in vendita"));
            } else if (!kind.allDays() && kind.fixedDay() == null
                    && (item.day() == null || !DAYS.contains(item.day()))) {
                errors.add(new FieldError(field + "giorno", "Scegli il 18, 19 o 20 dicembre 2026"));
            }
        }
        return errors;
    }

    /** Il giorno scritto sul biglietto: nessuno per l'abbonamento, quello fisso per il Business Day. */
    static LocalDate validOn(Kind kind, LocalDate chosen) {
        if (kind.allDays()) {
            return null;
        }
        return kind.fixedDay() != null ? kind.fixedDay() : chosen;
    }
}
