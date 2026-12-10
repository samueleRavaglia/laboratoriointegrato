package it.arcade.gates;

import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import it.arcade.common.validation.FieldError;
import tools.jackson.databind.JsonNode;

/**
 * Controlla il corpo di POST /varchi/letture.
 *
 * <p>Il corpo si legge come albero JSON e non direttamente in oggetti Java: così una lettura con
 * un campo sbagliato (per esempio una data scritta male) diventa uno scarto con la sua posizione,
 * e le altre letture dello stesso blocco vengono registrate lo stesso, come chiede il contratto.
 *
 * <p>Nessun accesso al database: varchi ed edizioni esistenti li passa il service.
 */
public final class GateReadingParser {

    static final int MAX_READINGS = 500;
    private static final Pattern TICKET_CODE = Pattern.compile("^\\S{1,50}$");

    /** Una lettura: o valida, o scartata con i suoi errori. */
    public record Parsed(GateReading reading, GateReadingsResult.Rejected rejected) {
    }

    private GateReadingParser() {
    }

    /** Errori del corpo intero (risposta 422): manca "letture", è vuoto o ha più di 500 letture. */
    public static List<FieldError> checkBody(JsonNode body) {
        JsonNode readings = body == null ? null : body.get("letture");
        if (readings == null || !readings.isArray()) {
            return List.of(new FieldError("letture", "Obbligatorio: una lista di letture"));
        }
        if (readings.isEmpty()) {
            return List.of(new FieldError("letture", "Serve almeno una lettura"));
        }
        if (readings.size() > MAX_READINGS) {
            return List.of(new FieldError("letture", "Al massimo " + MAX_READINGS + " letture per chiamata, ricevute "
                    + readings.size()));
        }
        return List.of();
    }

    /**
     * @param now l'ora dell'API (quella della fiera durante il simulatore): vale per le letture senza letto_il, come
     *            quelle dell'app dei varchi in Power Apps, che non conosce l'ora della giornata simulata
     */
    public static Parsed parse(int index, JsonNode node, Set<String> knownGates, Set<Integer> knownEditions,
                               OffsetDateTime now) {
        List<FieldError> errors = new ArrayList<>();
        if (node == null || !node.isObject()) {
            errors.add(new FieldError("lettura", "Deve essere un oggetto"));
            return rejected(index, errors);
        }

        Integer edition = null;
        JsonNode e = node.get("edizione");
        if (e == null || e.isNull()) {
            errors.add(new FieldError("edizione", "Obbligatorio"));
        } else if (!e.isIntegralNumber() || !e.canConvertToInt()) {
            errors.add(new FieldError("edizione", "Deve essere un anno, per esempio 2026"));
        } else if (!knownEditions.contains(e.intValue())) {
            errors.add(new FieldError("edizione", "Edizione sconosciuta: " + e.intValue()));
        } else {
            edition = e.intValue();
        }

        String ticket = text(node, "codice_biglietto", errors);
        if (ticket != null && !TICKET_CODE.matcher(ticket).matches()) {
            errors.add(new FieldError("codice_biglietto", "Senza spazi, al massimo 50 caratteri"));
            ticket = null;
        }

        String gate = text(node, "varco", errors);
        if (gate != null && !knownGates.contains(gate)) {
            errors.add(new FieldError("varco", "Valore non ammesso: " + gate));
            gate = null;
        }

        OffsetDateTime readAt = null;
        JsonNode w = node.get("letto_il");
        String when = null;
        if (w == null || w.isNull() || (w.isString() && w.stringValue().isBlank())) {
            readAt = now;
        } else {
            when = text(node, "letto_il", errors);
        }
        if (when != null) {
            try {
                readAt = OffsetDateTime.parse(when);
            } catch (DateTimeParseException ex) {
                errors.add(new FieldError("letto_il", "Data e ora con fuso orario, per esempio 2026-12-19T11:42:03+01:00"));
            }
        }

        Boolean passed = null;
        JsonNode p = node.get("esito_varco");
        if (p == null || p.isNull()) {
            errors.add(new FieldError("esito_varco", "Obbligatorio"));
        } else if (!p.isBoolean()) {
            errors.add(new FieldError("esito_varco", "Deve essere true (passato) o false (respinto)"));
        } else {
            passed = p.booleanValue();
        }

        if (!errors.isEmpty()) {
            return rejected(index, errors);
        }
        return new Parsed(new GateReading(index, edition, ticket, gate, readAt, passed), null);
    }

    private static String text(JsonNode node, String field, List<FieldError> errors) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || (value.isString() && value.stringValue().isBlank())) {
            errors.add(new FieldError(field, "Obbligatorio"));
            return null;
        }
        if (!value.isString()) {
            errors.add(new FieldError(field, "Deve essere un testo"));
            return null;
        }
        return value.stringValue();
    }

    private static Parsed rejected(int index, List<FieldError> errors) {
        return new Parsed(null, new GateReadingsResult.Rejected(index, List.copyOf(errors)));
    }
}
