package it.arcade.standvisits;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import it.arcade.common.validation.FieldError;
import tools.jackson.databind.JsonNode;

/**
 * Controlla il corpo di POST /stand/{codice}/scansioni (schema ScansioneNuova).
 *
 * <p>Il corpo si legge come albero JSON, come per le letture ai varchi: così ogni campo sbagliato diventa una voce
 * dell'elenco "errori" della risposta 422, e l'app sa cosa correggere mentre il visitatore è ancora allo stand.
 *
 * <p>Nessun accesso al database: edizioni e province ammesse le passa il service.
 */
public final class StandScanParser {

    /** Le fasce raccolte allo stand (FasciaEtaContatto nel contratto). Quali sono di minori lo dice core.fascia_eta. */
    static final Set<String> AGE_BANDS = Set.of("14-17", "18-24", "25-34", "35-44", "45+");
    static final int MAX_EMAIL = 254;
    static final int MAX_INTEREST = 200;

    private static final ZoneId FAIR_ZONE = ZoneId.of("Europe/Rome");
    private static final Pattern UUID_TEXT =
            Pattern.compile("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");
    private static final Pattern TICKET_CODE = Pattern.compile("^\\S{1,50}$");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    /** O una scansione valida, o l'elenco dei campi sbagliati. */
    public record Parsed(StandScan scan, List<FieldError> errors) {
    }

    private StandScanParser() {
    }

    public static Parsed parse(JsonNode body, Set<Integer> knownEditions, Set<String> knownProvinces) {
        List<FieldError> errors = new ArrayList<>();
        if (body == null || !body.isObject()) {
            return new Parsed(null, List.of(new FieldError("scansione", "Deve essere un oggetto JSON")));
        }

        UUID id = null;
        String idText = requiredText(body, "id_scansione", errors);
        if (idText != null) {
            if (UUID_TEXT.matcher(idText).matches()) {
                id = UUID.fromString(idText);
            } else {
                errors.add(new FieldError("id_scansione",
                        "Deve essere un UUID generato dall'app, per esempio 3f6c2a9e-1b7d-4c55-9a0e-6d2b8f41c7a3"));
            }
        }

        Integer edition = null;
        JsonNode e = body.get("edizione");
        if (e == null || e.isNull()) {
            errors.add(new FieldError("edizione", "Obbligatorio"));
        } else if (!e.isIntegralNumber() || !e.canConvertToInt()) {
            errors.add(new FieldError("edizione", "Deve essere un anno, per esempio 2026"));
        } else if (!knownEditions.contains(e.intValue())) {
            errors.add(new FieldError("edizione", "Edizione sconosciuta: " + e.intValue()));
        } else {
            edition = e.intValue();
        }

        OffsetDateTime scannedAt = null;
        String when = requiredText(body, "scansionata_il", errors);
        if (when != null) {
            try {
                scannedAt = OffsetDateTime.parse(when);
            } catch (DateTimeParseException ex) {
                errors.add(new FieldError("scansionata_il",
                        "Data e ora con fuso orario, per esempio 2026-12-19T12:14:31+01:00"));
            }
        }
        if (edition != null && scannedAt != null && scannedAt.atZoneSameInstant(FAIR_ZONE).getYear() != edition) {
            errors.add(new FieldError("scansionata_il", "Non è nell'anno dell'edizione " + edition + ": " + when));
        }

        String ticket = optionalText(body, "codice_biglietto", errors);
        if (ticket != null && !TICKET_CODE.matcher(ticket).matches()) {
            errors.add(new FieldError("codice_biglietto", "Senza spazi, al massimo 50 caratteri"));
        }

        String ageBand = requiredText(body, "fascia_eta", errors);
        if (ageBand != null && !AGE_BANDS.contains(ageBand)) {
            errors.add(new FieldError("fascia_eta", "Valore non ammesso: " + ageBand + " (14-17, 18-24, 25-34, 35-44, 45+)"));
        }

        String province = optionalText(body, "provincia", errors);
        if (province != null) {
            province = province.trim().toUpperCase(Locale.ROOT);
            if (!knownProvinces.contains(province)) {
                errors.add(new FieldError("provincia",
                        "Sigla sconosciuta: " + province + " (per esempio MI; si lascia vuota se il visitatore non la dice)"));
            }
        }

        Boolean consent = null;
        JsonNode c = body.get("consenso_marketing");
        if (c == null || c.isNull()) {
            errors.add(new FieldError("consenso_marketing", "Obbligatorio: il consenso non si presume mai"));
        } else if (!c.isBoolean()) {
            errors.add(new FieldError("consenso_marketing", "Deve essere true o false"));
        } else {
            consent = c.booleanValue();
        }

        String email = optionalText(body, "email", errors);
        if (email != null) {
            email = email.trim();
            if (email.length() > MAX_EMAIL || !EMAIL.matcher(email).matches()) {
                errors.add(new FieldError("email", "Indirizzo non valido: va corretto prima di salvare la scansione"));
            }
        }

        String interest = optionalText(body, "interesse", errors);
        if (interest != null) {
            interest = interest.trim();
            if (interest.length() > MAX_INTEREST) {
                errors.add(new FieldError("interesse", "Al massimo " + MAX_INTEREST + " caratteri"));
            }
        }

        if (!errors.isEmpty()) {
            return new Parsed(null, List.copyOf(errors));
        }
        return new Parsed(new StandScan(id, edition, scannedAt, ticket, ageBand, province, consent, email, interest), List.of());
    }

    private static String requiredText(JsonNode node, String field, List<FieldError> errors) {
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

    /** Un campo facoltativo: assente, null o vuoto valgono "non mandato". */
    private static String optionalText(JsonNode node, String field, List<FieldError> errors) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || (value.isString() && value.stringValue().isBlank())) {
            return null;
        }
        if (!value.isString()) {
            errors.add(new FieldError(field, "Deve essere un testo"));
            return null;
        }
        return value.stringValue();
    }
}
