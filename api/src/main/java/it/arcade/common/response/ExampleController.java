package it.arcade.common.response;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Scheletro delle API (F-09): risponde a ogni endpoint del contratto con il suo esempio.
 *
 * <p>Il mapping "/**" ha la priorità più bassa: quando un endpoint avrà il suo controller vero
 * (per esempio POST /contratti in COM-06), Spring userà quello e gli altri continueranno
 * a rispondere con gli esempi.
 *
 * <p>L'header {@code Prefer: code=409} chiede l'esempio di un altro codice documentato,
 * per provare nei flussi Power Automate anche i rami di errore.
 *
 * <p>Chiave API, token e ruoli li controlla Spring Security prima di arrivare qui
 * (it.arcade.security.SecurityConfig, F-14): questo controller risponde solo a chi ha già passato i controlli.
 */
@RestController
public class ExampleController {

    static final String EXAMPLE_HEADER = "X-Arcade-Esempio";
    private static final Pattern PREFER_CODE = Pattern.compile("code=(\\d{3})");

    private final OpenApiExamples examples;

    public ExampleController(OpenApiExamples examples) {
        this.examples = examples;
    }

    @RequestMapping("/**")
    public ResponseEntity<?> respond(HttpServletRequest request,
                                     @RequestHeader(value = "Prefer", required = false) String prefer) {
        String path = pathWithoutPrefix(request);
        Optional<OpenApiExamples.Operation> found = examples.find(request.getMethod(), path);

        if (found.isEmpty()) {
            List<String> allowed = examples.methodsFor(path);
            if (allowed.isEmpty()) {
                return problem(HttpStatus.NOT_FOUND, "Il percorso " + path + " non è nel contratto api/openapi.yaml.");
            }
            return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                    .header(HttpHeaders.ALLOW, String.join(", ", allowed))
                    .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .body(ProblemDetail.forStatusAndDetail(HttpStatus.METHOD_NOT_ALLOWED,
                            request.getMethod() + " non è previsto per " + path + "."));
        }

        OpenApiExamples.Operation operation = found.get();
        int status = requestedStatus(prefer).orElse(operation.defaultStatus());
        OpenApiExamples.Example example = operation.examples().get(status);
        if (example == null) {
            return problem(HttpStatus.BAD_REQUEST, "Il contratto non documenta la risposta " + status + " per "
                    + operation.method() + " " + operation.pathTemplate() + ". Codici disponibili: "
                    + operation.examples().keySet() + ".");
        }

        ResponseEntity.BodyBuilder response = ResponseEntity.status(status).header(EXAMPLE_HEADER, "true");
        if (example.mediaType() == null || example.body() == null) {
            return response.build();
        }
        return response.contentType(mediaType(example.mediaType())).body(example.body());
    }

    /** I testi (CSV, eventi SSE) escono in UTF-8, così le lettere accentate restano corrette. */
    private static MediaType mediaType(String value) {
        MediaType type = MediaType.parseMediaType(value);
        return "text".equals(type.getType()) ? new MediaType(type, StandardCharsets.UTF_8) : type;
    }

    private static String pathWithoutPrefix(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return path.length() > 1 && path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
    }

    private static Optional<Integer> requestedStatus(String prefer) {
        if (prefer == null) {
            return Optional.empty();
        }
        Matcher matcher = PREFER_CODE.matcher(prefer);
        return matcher.find() ? Optional.of(Integer.parseInt(matcher.group(1))) : Optional.empty();
    }

    private static ResponseEntity<ProblemDetail> problem(HttpStatus status, String detail) {
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(ProblemDetail.forStatusAndDetail(status, detail));
    }
}
