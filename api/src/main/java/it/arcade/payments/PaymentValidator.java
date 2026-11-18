package it.arcade.payments;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.util.StringUtils;

import it.arcade.common.validation.FieldError;

/**
 * Le regole di POST /pagamenti che non hanno bisogno del database. Senza dipendenze: si prova senza Spring.
 */
public final class PaymentValidator {

    static final Pattern CONTRACT_CODE = Pattern.compile("^C[0-9]{4}-[0-9]{4}$");
    static final Set<String> TYPES = Set.of("acconto", "saldo");

    private PaymentValidator() {
    }

    /** @param today la data di oggi nel fuso della fiera: un pagamento non può essere registrato nel futuro */
    public static List<FieldError> validate(PaymentRequest request, LocalDate today) {
        List<FieldError> errors = new ArrayList<>();

        if (!StringUtils.hasText(request.contractCode())) {
            errors.add(new FieldError("codice_contratto", "Obbligatorio"));
        } else if (!CONTRACT_CODE.matcher(request.contractCode()).matches()) {
            errors.add(new FieldError("codice_contratto",
                    "Formato non valido: " + request.contractCode() + " (esempio: C2026-0075)"));
        }
        if (!StringUtils.hasText(request.type())) {
            errors.add(new FieldError("tipo", "Obbligatorio"));
        } else if (!TYPES.contains(request.type())) {
            errors.add(new FieldError("tipo", "Valore non ammesso: " + request.type() + " (acconto o saldo)"));
        }
        if (request.dueOn() == null) {
            errors.add(new FieldError("scadenza", "Obbligatoria"));
        }
        if (request.paidOn() != null && request.paidOn().isAfter(today)) {
            errors.add(new FieldError("pagato_il", "Data nel futuro: " + request.paidOn()
                    + " (un pagamento si registra quando è avvenuto)"));
        }
        BigDecimal amount = request.amount();
        if (amount != null) {
            if (amount.signum() < 0) {
                errors.add(new FieldError("importo_eur", "Non può essere negativo"));
            } else if (amount.stripTrailingZeros().scale() > 2) {
                // Il database salva due decimali: senza questo controllo arrotonderebbe in silenzio.
                errors.add(new FieldError("importo_eur", "Al massimo 2 decimali"));
            }
        }
        return errors;
    }
}
