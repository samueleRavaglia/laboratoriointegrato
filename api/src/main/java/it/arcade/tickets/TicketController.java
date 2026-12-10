package it.arcade.tickets;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /biglietti: l'acquisto dal sito pubblico. Aperto come il sito (una pagina non può custodire una chiave) e
 * senza pagamento vero. Il gateway di F-19 non lo espone: da Internet non è raggiungibile.
 * Prima di un uso reale servono il pagamento e un limite alle richieste.
 */
@RestController
public class TicketController {

    private final TicketService service;

    public TicketController(TicketService service) {
        this.service = service;
    }

    @PostMapping(path = "/biglietti", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<TicketOrderView> purchase(@RequestBody TicketOrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.issue(request));
    }
}
