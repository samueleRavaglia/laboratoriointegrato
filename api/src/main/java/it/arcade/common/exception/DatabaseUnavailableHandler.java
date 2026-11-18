package it.arcade.common.exception;

import java.net.URI;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Database spento o irraggiungibile: 503 in problem+json con Retry-After, invece di un 500 generico.
 *
 * <p>Così Power Automate capisce che è un problema temporaneo e ritenta la chiamata: grazie
 * all'idempotenza di POST /contratti il nuovo tentativo non crea doppioni.
 */
@RestControllerAdvice
public class DatabaseUnavailableHandler {

    private static final Logger LOG = LoggerFactory.getLogger(DatabaseUnavailableHandler.class);
    private static final String RETRY_AFTER_SECONDS = "30";

    /**
     * CannotCreateTransactionException: la transazione non parte perché non c'è una connessione.
     * DataAccessResourceFailureException: la connessione cade durante una query.
     */
    @ExceptionHandler({CannotCreateTransactionException.class, DataAccessResourceFailureException.class})
    public ResponseEntity<ProblemDetail> databaseUnavailable(Exception exception) {
        LOG.error("Database non raggiungibile: {}", exception.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "Il database non risponde: riprova tra " + RETRY_AFTER_SECONDS + " secondi.");
        problem.setType(URI.create("https://arcade-milano.invalid/errori/database-non-disponibile"));
        problem.setTitle("Servizio temporaneamente non disponibile");
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header(HttpHeaders.RETRY_AFTER, RETRY_AFTER_SECONDS)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }
}
