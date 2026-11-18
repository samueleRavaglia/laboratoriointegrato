package it.arcade.gates;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import tools.jackson.databind.JsonNode;

/**
 * POST /varchi/letture (STF-05): i tornelli e il simulatore inviano le letture in tempo reale,
 * con la chiave SERVIZIO_TORNELLI (SecurityConfig). Le letture valide entrano subito in core.ingresso,
 * quindi il cruscotto le vede alla lettura successiva delle viste mart.
 */
@RestController
public class GateReadingController {

    private final GateReadingService service;

    public GateReadingController(GateReadingService service) {
        this.service = service;
    }

    @PostMapping(path = "/varchi/letture", consumes = MediaType.APPLICATION_JSON_VALUE)
    public GateReadingsResult register(@RequestBody JsonNode body) {
        return service.register(body);
    }
}
