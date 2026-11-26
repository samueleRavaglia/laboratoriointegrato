package it.arcade.common.exception;

import java.net.URI;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import it.arcade.common.validation.FieldError;

/**
 * Errori nel formato del contratto (application/problem+json, RFC 9457).
 *
 * <p>Restituisce un {@link ErrorResponseException}: basta lanciarlo da un service o da un controller
 * e Spring MVC lo trasforma nella risposta giusta (spring.mvc.problemdetails.enabled=true),
 * compreso il campo "instance" con il percorso della richiesta.
 */
public final class Problems {

    private static final String BASE = "https://arcade-milano.invalid/errori/";

    private Problems() {
    }

    /** 422 con l'elenco dei campi non validi (risposta DatiNonValidi del contratto). */
    public static ErrorResponseException invalid(String detail, List<FieldError> errors) {
        ProblemDetail problem = problem(HttpStatus.UNPROCESSABLE_CONTENT, "validazione", "Dati non validi", detail);
        problem.setProperty("errori", List.copyOf(errors));
        return new ErrorResponseException(HttpStatus.UNPROCESSABLE_CONTENT, problem, null);
    }

    /** 409: la richiesta è valida ma in conflitto con quello che c'è già nel database. */
    public static ErrorResponseException conflict(String type, String title, String detail) {
        return new ErrorResponseException(HttpStatus.CONFLICT, problem(HttpStatus.CONFLICT, type, title, detail), null);
    }

    /** 404 (risposta NonTrovato del contratto). */
    public static ErrorResponseException notFound(String detail) {
        return new ErrorResponseException(HttpStatus.NOT_FOUND,
                problem(HttpStatus.NOT_FOUND, "non-trovato", "Non trovato", detail), null);
    }

    private static ProblemDetail problem(HttpStatus status, String type, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(BASE + type));
        problem.setTitle(title);
        return problem;
    }
}
