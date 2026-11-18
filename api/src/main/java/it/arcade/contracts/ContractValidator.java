package it.arcade.contracts;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.util.StringUtils;

import it.arcade.common.validation.FieldError;

/**
 * Le regole di POST /contratti che non hanno bisogno del database: campi obbligatori, formati,
 * decimali e i due controlli sugli importi (A22 e somma delle righe). Sono le stesse del back-office.
 *
 * <p>È una classe senza dipendenze, così si prova con test veloci senza avviare Spring.
 */
public final class ContractValidator {

    static final Pattern CONTRACT_CODE = Pattern.compile("^C[0-9]{4}-[0-9]{4}$");
    static final Pattern STAND_CODE = Pattern.compile("^P[1-3]-[A-Z][0-9]{2}$");
    static final Pattern EXHIBITOR_CODE = Pattern.compile("^ESP[0-9]{3,}$");

    /** Regola A22: l'imponibile può differire dal calcolo al massimo di un centesimo. */
    static final BigDecimal TOLERANCE = new BigDecimal("0.01");

    private ContractValidator() {
    }

    public static List<FieldError> validate(ContractRequest request) {
        List<FieldError> errors = new ArrayList<>();

        pattern(errors, "codice", request.code(), CONTRACT_CODE, "C2026-0075");
        required(errors, "edizione", request.edition());
        if (request.exhibitor() == null) {
            errors.add(new FieldError("espositore", "Obbligatorio"));
        } else {
            pattern(errors, "espositore.codice", request.exhibitor().code(), EXHIBITOR_CODE, "ESP042");
        }
        pattern(errors, "codice_stand", request.standCode(), STAND_CODE, "P1-C04");
        required(errors, "data_firma", request.signedOn());
        amount(errors, "imponibile_listino_eur", request.listPrice(), 2);
        amount(errors, "imponibile_eur", request.netPrice(), 2);
        if (amount(errors, "sconto_pct", request.discount(), 4) && request.discount().compareTo(BigDecimal.ONE) > 0) {
            errors.add(new FieldError("sconto_pct", "Deve essere tra 0 e 1 (0.05 = 5%)"));
        }
        required(errors, "rinnovo", request.renewal());
        lines(errors, request.lines());

        // I controlli sugli importi hanno senso solo se tutti i numeri ci sono e sono validi.
        if (errors.isEmpty()) {
            checkNetPrice(errors, request);
            checkLinesTotal(errors, request);
        }
        return errors;
    }

    /** A22: imponibile_eur = imponibile_listino_eur × (1 − sconto_pct), arrotondato al centesimo. */
    private static void checkNetPrice(List<FieldError> errors, ContractRequest request) {
        BigDecimal expected = request.listPrice()
                .multiply(BigDecimal.ONE.subtract(request.discount()))
                .setScale(2, RoundingMode.HALF_UP);
        if (expected.subtract(request.netPrice()).abs().compareTo(TOLERANCE) > 0) {
            errors.add(new FieldError("imponibile_eur", "Atteso " + expected.toPlainString()
                    + " (imponibile_listino_eur × (1 − sconto_pct)), ricevuto " + euro(request.netPrice())));
        }
    }

    /** Le righe sono prima dello sconto: la loro somma deve essere uguale all'imponibile di listino. */
    private static void checkLinesTotal(List<FieldError> errors, ContractRequest request) {
        BigDecimal total = request.lines().stream()
                .map(ContractRequest.Line::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.compareTo(request.listPrice()) != 0) {
            errors.add(new FieldError("righe", "La somma degli importi delle righe (" + euro(total)
                    + ") è diversa da imponibile_listino_eur (" + euro(request.listPrice()) + ")"));
        }
    }

    private static void lines(List<FieldError> errors, List<ContractRequest.Line> lines) {
        if (lines == null || lines.isEmpty()) {
            errors.add(new FieldError("righe", "Serve almeno una riga"));
            return;
        }
        Set<Integer> numbers = new HashSet<>();
        for (int i = 0; i < lines.size(); i++) {
            String prefix = "righe[" + i + "].";
            ContractRequest.Line line = lines.get(i);
            if (line == null) {
                errors.add(new FieldError("righe[" + i + "]", "Riga vuota"));
                continue;
            }
            if (line.number() == null || line.number() < 1) {
                errors.add(new FieldError(prefix + "riga", "Obbligatorio, da 1 in su"));
            } else if (!numbers.add(line.number())) {
                errors.add(new FieldError(prefix + "riga", "Numero di riga ripetuto: " + line.number()));
            }
            text(errors, prefix + "codice_voce", line.itemCode());
            text(errors, prefix + "descrizione", line.description());
            amount(errors, prefix + "quantita", line.quantity(), 2);
            amount(errors, prefix + "prezzo_unitario_eur", line.unitPrice(), 2);
            amount(errors, prefix + "importo_eur", line.amount(), 2);
        }
    }

    private static void required(List<FieldError> errors, String field, Object value) {
        if (value == null) {
            errors.add(new FieldError(field, "Obbligatorio"));
        }
    }

    private static void text(List<FieldError> errors, String field, String value) {
        if (!StringUtils.hasText(value)) {
            errors.add(new FieldError(field, "Obbligatorio"));
        }
    }

    private static void pattern(List<FieldError> errors, String field, String value, Pattern pattern, String example) {
        if (!StringUtils.hasText(value)) {
            errors.add(new FieldError(field, "Obbligatorio"));
        } else if (!pattern.matcher(value).matches()) {
            errors.add(new FieldError(field, "Formato non valido: " + value + " (esempio: " + example + ")"));
        }
    }

    /**
     * Un numero non negativo con al massimo {@code maxDecimals} decimali: il database salva euro con 2 decimali
     * e lo sconto con 4. Senza questo controllo un valore verrebbe arrotondato in silenzio, e un nuovo
     * tentativo dello stesso contratto risulterebbe "diverso" (409).
     */
    private static boolean amount(List<FieldError> errors, String field, BigDecimal value, int maxDecimals) {
        if (value == null) {
            errors.add(new FieldError(field, "Obbligatorio"));
            return false;
        }
        if (value.signum() < 0) {
            errors.add(new FieldError(field, "Non può essere negativo"));
            return false;
        }
        if (value.stripTrailingZeros().scale() > maxDecimals) {
            errors.add(new FieldError(field, "Al massimo " + maxDecimals + " decimali"));
            return false;
        }
        return true;
    }

    private static String euro(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
