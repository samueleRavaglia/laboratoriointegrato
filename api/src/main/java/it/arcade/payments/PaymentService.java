package it.arcade.payments;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import it.arcade.common.exception.Problems;
import it.arcade.common.validation.FieldError;

/**
 * Registra un acconto o un saldo arrivato da Power Automate (COM-12). Chiave: contratto + tipo.
 *
 * <ol>
 *   <li>dati del pagamento (PaymentValidator) → 422;</li>
 *   <li>in una transazione, con gli invii dello stesso pagamento in fila: il contratto deve esistere
 *       ed essere arrivato dall'API (origine power_apps) → altrimenti 422;</li>
 *   <li>pagamento nuovo → inserito, 201; già presente → aggiornato se cambia qualcosa, 200.</li>
 * </ol>
 *
 * <p>Perché solo contratti power_apps: i contratti storici (2024–2025) e i loro pagamenti si ricaricano da zero
 * dai file (etl/sql/03_transform/55_contratti.sql). Un pagamento scritto qui su un contratto storico
 * sparirebbe al caricamento successivo.
 */
@Service
public class PaymentService {

    public enum Outcome { CREATED, UPDATED, UNCHANGED }

    public record Result(Outcome outcome, PaymentView payment) {
    }

    private static final ZoneId FAIR_ZONE = ZoneId.of("Europe/Rome");
    static final String ORIGIN_API = "power_apps";

    private final PaymentRepository repository;
    private final TransactionTemplate transaction;

    public PaymentService(PaymentRepository repository, TransactionTemplate transaction) {
        this.repository = repository;
        this.transaction = transaction;
    }

    public Result register(PaymentRequest request) {
        List<FieldError> errors = PaymentValidator.validate(request, LocalDate.now(FAIR_ZONE));
        if (!errors.isEmpty()) {
            throw Problems.invalid("Il pagamento non è valido.", errors);
        }
        return transaction.execute(status -> registerInTransaction(request));
    }

    private Result registerInTransaction(PaymentRequest request) {
        repository.lock(request.contractCode(), request.type());

        Optional<String> origin = repository.contractOrigin(request.contractCode());
        if (origin.isEmpty()) {
            throw Problems.invalid("Il pagamento fa riferimento a un contratto che non esiste.", List.of(new FieldError(
                    "codice_contratto", "Il contratto " + request.contractCode() + " non esiste in core")));
        }
        if (!ORIGIN_API.equals(origin.get())) {
            throw Problems.invalid("Il pagamento fa riferimento a un contratto storico.", List.of(new FieldError(
                    "codice_contratto", "Il contratto " + request.contractCode()
                            + " è storico: i suoi pagamenti arrivano dal caricamento dei file, non dall'API")));
        }

        Optional<PaymentView> existing = repository.find(request.contractCode(), request.type());
        if (existing.isEmpty()) {
            repository.insert(request);
            return new Result(Outcome.CREATED, repository.find(request.contractCode(), request.type()).orElseThrow());
        }
        if (same(existing.get(), request)) {
            return new Result(Outcome.UNCHANGED, existing.get());   // nuovo tentativo: nessuna scrittura
        }
        repository.update(request);
        return new Result(Outcome.UPDATED, repository.find(request.contractCode(), request.type()).orElseThrow());
    }

    private static boolean same(PaymentView saved, PaymentRequest received) {
        return saved.dueOn().equals(received.dueOn())
                && Objects.equals(saved.paidOn(), received.paidOn())
                && sameAmount(saved.amount(), received.amount());
    }

    /** 3652.56 e 3652.560 sono lo stesso importo; due importi assenti sono uguali. */
    private static boolean sameAmount(BigDecimal a, BigDecimal b) {
        if (a == null || b == null) {
            return a == b;
        }
        return a.compareTo(b) == 0;
    }
}
