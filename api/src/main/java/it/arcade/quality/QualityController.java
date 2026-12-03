package it.arcade.quality;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import it.arcade.common.exception.Problems;
import it.arcade.common.validation.FieldError;

/**
 * GET /qualita/anomalie (STF-09), solo per il ruolo STAFF (SecurityConfig). Senza parametri conta tutto il
 * registro: commerciale e letture in tempo reale non appartengono a un'edizione e resterebbero fuori.
 */
@RestController
public class QualityController {

    private static final int FIRST_EDITION = 2024;

    private final QualityRepository repository;

    public QualityController(QualityRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/qualita/anomalie")
    public DataQuality issues(@RequestParam(name = "edizione", required = false) Integer edition,
                              @RequestParam(name = "sorgente", required = false) String source) {
        if (edition != null && edition < FIRST_EDITION) {
            throw Problems.invalid("Edizione non valida.",
                    List.of(new FieldError("edizione", "La prima edizione è il " + FIRST_EDITION + ".")));
        }
        return new DataQuality(repository.issues(edition, source == null || source.isBlank() ? null : source));
    }
}
