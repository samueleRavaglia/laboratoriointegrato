package it.arcade.payments;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /pagamenti (COM-12): Power Automate registra un acconto o un saldo 2026, con la chiave
 * SERVIZIO_POWER_AUTOMATE (SecurityConfig). Lo stato (pagato, in ritardo, insoluto) non si invia e non si salva:
 * lo calcola mart.pagamenti_stato, che Power BI legge.
 */
@RestController
public class PaymentController {

    private final PaymentService service;

    public PaymentController(PaymentService service) {
        this.service = service;
    }

    @PostMapping(path = "/pagamenti", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<PaymentView> register(@RequestBody PaymentRequest request) {
        PaymentService.Result result = service.register(request);
        HttpStatus status = result.outcome() == PaymentService.Outcome.CREATED ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result.payment());
    }
}
