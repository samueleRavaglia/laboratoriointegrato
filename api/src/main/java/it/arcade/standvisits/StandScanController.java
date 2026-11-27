package it.arcade.standvisits;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import tools.jackson.databind.JsonNode;

/**
 * POST /stand/{codice}/scansioni (POR-03): l'app di scansione del BAD (POR-05) manda ogni scansione allo stand,
 * in tempo reale, con la chiave SERVIZIO_APP_SCANNER (SecurityConfig). La visita entra subito nelle viste mart:
 * portale espositori e cruscotto la vedono alla lettura successiva.
 */
@RestController
public class StandScanController {

    private final StandScanService service;

    public StandScanController(StandScanService service) {
        this.service = service;
    }

    @PostMapping(path = "/stand/{codice}/scansioni", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<StandScanResult> register(@PathVariable("codice") String standCode, @RequestBody JsonNode body) {
        StandScanService.Result result = service.register(standCode, body);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.scan());
    }
}
