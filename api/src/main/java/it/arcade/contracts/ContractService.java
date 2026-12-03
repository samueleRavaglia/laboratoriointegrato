package it.arcade.contracts;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import it.arcade.common.exception.Problems;
import it.arcade.common.validation.FieldError;
import it.arcade.security.ExhibitorAccountRepository;

/**
 * Registra un contratto firmato arrivato da Power Automate (COM-06).
 *
 * <p>Ordine dei controlli:
 * <ol>
 *   <li>dati del contratto (ContractValidator) → 422;</li>
 *   <li>codice già presente: stessi dati → 200 (nuovo tentativo del flusso), dati diversi → 409;</li>
 *   <li>edizione, stand ed espositore nel database → 422;</li>
 *   <li>stand già venduto nell'edizione → 409;</li>
 *   <li>scrittura di espositore nuovo, contratto, righe e account del portale in una sola transazione → 201.</li>
 * </ol>
 *
 * <p>Idempotenza: Power Automate ritenta se non riceve risposta, quindi lo stesso contratto può arrivare
 * più volte, anche nello stesso istante. Gli invii con lo stesso codice si mettono in fila
 * (ContractRepository.lockContractCode): il secondo parte quando il primo ha finito e trova il contratto.
 * Restano i casi tra contratti diversi (stesso stand, stesso espositore nuovo): li fermano la chiave
 * primaria e il vincolo UNIQUE (edizione, codice_stand); la transazione annullata si ripete una volta.
 */
@Service
public class ContractService {

    public enum Outcome { CREATED, ALREADY_PRESENT }

    public record Result(Outcome outcome, ContractView contract) {
    }

    private final ContractRepository repository;
    private final ExhibitorAccountRepository accounts;
    private final TransactionTemplate transaction;

    public ContractService(ContractRepository repository, ExhibitorAccountRepository accounts,
                           TransactionTemplate transaction) {
        this.repository = repository;
        this.accounts = accounts;
        this.transaction = transaction;
    }

    public Result register(ContractRequest request) {
        List<FieldError> errors = ContractValidator.validate(request);
        if (!errors.isEmpty()) {
            throw Problems.invalid("Il contratto " + Objects.toString(request.code(), "senza codice")
                    + " ha dati non validi.", errors);
        }
        try {
            return transaction.execute(status -> registerInTransaction(request));
        } catch (DuplicateKeyException concurrentWrite) {
            return transaction.execute(status -> registerInTransaction(request));
        }
    }

    /** GET /contratti/{codice}: lo stesso contratto che POST /contratti restituisce dopo la scrittura. */
    public ContractView find(String contractCode) {
        return repository.find(contractCode)
                .orElseThrow(() -> Problems.notFound("Il contratto " + contractCode + " non esiste."));
    }

    private Result registerInTransaction(ContractRequest request) {
        repository.lockContractCode(request.code());
        Optional<ContractView> existing = repository.find(request.code());
        if (existing.isPresent()) {
            List<String> different = differences(existing.get(), request);
            if (different.isEmpty()) {
                return new Result(Outcome.ALREADY_PRESENT, existing.get());
            }
            throw Problems.conflict("contratto-diverso", "Codice contratto già usato",
                    "Il contratto " + request.code() + " esiste già con dati diversi: " + String.join(", ", different) + ".");
        }

        List<FieldError> errors = new ArrayList<>();
        if (!repository.editionExists(request.edition())) {
            errors.add(new FieldError("edizione", "Edizione sconosciuta: " + request.edition()));
        }
        if (!repository.standExists(request.standCode())) {
            errors.add(new FieldError("codice_stand", "Stand sconosciuto: " + request.standCode()));
        }
        Optional<String> knownExhibitor = repository.exhibitorName(request.exhibitor().code());
        if (knownExhibitor.isEmpty() && !StringUtils.hasText(request.exhibitor().companyName())) {
            errors.add(new FieldError("espositore.ragione_sociale", "Obbligatoria per un espositore nuovo ("
                    + request.exhibitor().code() + " non è in archivio)"));
        }
        if (!errors.isEmpty()) {
            throw Problems.invalid("Il contratto " + request.code() + " fa riferimento a dati che non esistono.", errors);
        }

        Optional<String> standTakenBy = repository.contractForStand(request.edition(), request.standCode());
        if (standTakenBy.isPresent()) {
            throw Problems.conflict("stand-venduto", "Stand già venduto", "Lo stand " + request.standCode()
                    + " ha già un contratto per l'edizione " + request.edition() + " (" + standTakenBy.get() + ").");
        }

        // Un espositore già in archivio non viene modificato: l'anagrafica la gestisce il back-office.
        if (knownExhibitor.isEmpty()) {
            repository.insertExhibitor(request.exhibitor());
        }
        repository.insert(request);
        // POR-06: l'espositore ha il suo account del portale, senza password finché lo staff non la imposta.
        accounts.createIfMissing(request.exhibitor().code());
        return new Result(Outcome.CREATED, repository.find(request.code()).orElseThrow());
    }

    /** I campi del contratto salvato che non coincidono con quelli ricevuti (vuoto = stesso contratto). */
    private static List<String> differences(ContractView saved, ContractRequest received) {
        List<String> fields = new ArrayList<>();
        if (saved.edition() != received.edition()) fields.add("edizione");
        if (!saved.exhibitor().code().equals(received.exhibitor().code())) fields.add("espositore.codice");
        if (!saved.standCode().equals(received.standCode())) fields.add("codice_stand");
        if (!saved.signedOn().equals(received.signedOn())) fields.add("data_firma");
        if (!sameNumber(saved.listPrice(), received.listPrice())) fields.add("imponibile_listino_eur");
        if (!sameNumber(saved.discount(), received.discount())) fields.add("sconto_pct");
        if (!sameNumber(saved.netPrice(), received.netPrice())) fields.add("imponibile_eur");
        if (saved.renewal() != received.renewal()) fields.add("rinnovo");
        if (!sameLines(saved.lines(), received.lines())) fields.add("righe");
        return fields;
    }

    private static boolean sameLines(List<ContractView.Line> saved, List<ContractRequest.Line> received) {
        if (saved.size() != received.size()) {
            return false;
        }
        List<ContractRequest.Line> sorted = received.stream()
                .sorted((a, b) -> Integer.compare(a.number(), b.number()))
                .toList();
        for (int i = 0; i < saved.size(); i++) {
            ContractView.Line a = saved.get(i);
            ContractRequest.Line b = sorted.get(i);
            if (a.number() != b.number()
                    || !a.itemCode().equals(b.itemCode())
                    || !a.description().equals(b.description())
                    || !sameNumber(a.quantity(), b.quantity())
                    || !sameNumber(a.unitPrice(), b.unitPrice())
                    || !sameNumber(a.amount(), b.amount())) {
                return false;
            }
        }
        return true;
    }

    /** 12816 e 12816.00 sono lo stesso importo: compareTo ignora i decimali a zero, equals no. */
    private static boolean sameNumber(BigDecimal a, BigDecimal b) {
        return a.compareTo(b) == 0;
    }
}
