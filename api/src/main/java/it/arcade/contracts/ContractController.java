package it.arcade.contracts;

import java.net.URI;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /contratti (COM-06): Power Automate lo chiama quando un contratto diventa Firmato in Dataverse.
 * Può farlo solo chi ha la chiave SERVIZIO_POWER_AUTOMATE (SecurityConfig).
 *
 * <p>GET /contratti/{codice} (COM-08): il flusso controlla che un invio sia arrivato, lo staff legge un contratto.
 * Possono farlo la chiave SERVIZIO_POWER_AUTOMATE e lo staff (SecurityConfig).
 *
 * <p>Il controller traduce soltanto: le regole stanno in ContractValidator e ContractService.
 */
@RestController
public class ContractController {

    private final ContractService service;

    public ContractController(ContractService service) {
        this.service = service;
    }

    @PostMapping(path = "/contratti", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ContractView> create(@RequestBody ContractRequest request, HttpServletRequest http) {
        ContractService.Result result = service.register(request);
        if (result.outcome() == ContractService.Outcome.ALREADY_PRESENT) {
            return ResponseEntity.ok(result.contract());   // 200: nuovo tentativo, nulla di duplicato
        }
        URI location = URI.create(http.getContextPath() + "/contratti/" + result.contract().code());
        return ResponseEntity.created(location).body(result.contract());
    }

    /** Il contratto come è salvato in core, con le righe; 404 se il codice non esiste. */
    @GetMapping("/contratti/{codice}")
    public ContractView get(@PathVariable("codice") String code) {
        return service.find(code);
    }
}
