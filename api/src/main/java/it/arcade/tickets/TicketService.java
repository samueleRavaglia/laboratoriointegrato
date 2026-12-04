package it.arcade.tickets;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import it.arcade.common.exception.Problems;
import it.arcade.common.validation.FieldError;

/** Emette i biglietti comprati sul sito: tutti quelli dell'ordine in una transazione, o nessuno. */
@Service
public class TicketService {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";   // senza 0/O e 1/I

    private final SecureRandom random = new SecureRandom();
    private final TicketRepository repository;
    private final TransactionTemplate transaction;

    public TicketService(TicketRepository repository, TransactionTemplate transaction) {
        this.repository = repository;
        this.transaction = transaction;
    }

    public TicketOrderView issue(TicketOrderRequest request) {
        List<FieldError> errors = TicketCatalog.validate(request);
        if (!errors.isEmpty()) {
            throw Problems.invalid("L'ordine non è valido.", errors);
        }
        return transaction.execute(status -> issueInTransaction(request));
    }

    private TicketOrderView issueInTransaction(TicketOrderRequest request) {
        String orderId = "OWEB-" + randomPart(8);
        List<TicketOrderView.Ticket> issued = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (TicketOrderRequest.Item item : request.tickets()) {
            TicketCatalog.Kind kind = TicketCatalog.KINDS.get(item.type());
            LocalDate validOn = TicketCatalog.validOn(kind, item.day());
            String code = "AM26-" + randomPart(6);
            repository.insert(code, orderId, item.type(), validOn, kind.price(), kind.people(), kind.ageBand());
            issued.add(new TicketOrderView.Ticket(code, item.type(), validOn, kind.price()));
            total = total.add(kind.price());
        }
        return new TicketOrderView(orderId, total, issued);
    }

    private String randomPart(int length) {
        StringBuilder text = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            text.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return text.toString();
    }
}
