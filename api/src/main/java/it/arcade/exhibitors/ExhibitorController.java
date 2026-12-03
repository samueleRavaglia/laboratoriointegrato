package it.arcade.exhibitors;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import it.arcade.common.exception.Problems;

/**
 * GET /espositori/{codice} (COM-08): l'anagrafica di un espositore come è salvata nel database.
 * Serve al flusso di Power Automate per sapere se un espositore è già arrivato, e allo staff.
 * Possono chiamarlo la chiave SERVIZIO_POWER_AUTOMATE e lo staff (SecurityConfig).
 */
@RestController
public class ExhibitorController {

    private final ExhibitorRepository repository;

    public ExhibitorController(ExhibitorRepository repository) {
        this.repository = repository;
    }

    /** 404 se il codice non esiste. */
    @GetMapping("/espositori/{codice}")
    public ExhibitorView get(@PathVariable("codice") String code) {
        return repository.find(code)
                .orElseThrow(() -> Problems.notFound("L'espositore " + code + " non esiste."));
    }
}
