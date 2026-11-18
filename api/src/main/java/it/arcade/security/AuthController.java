package it.arcade.security;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.fasterxml.jackson.annotation.JsonProperty;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Login e utente collegato (/auth/login e /auth/me nel contratto).
 *
 * <p>È il primo controller vero: per questi due percorsi Spring usa questa classe al posto
 * dello scheletro con gli esempi (ExampleController). I nomi JSON seguono il contratto
 * (scade_il, ragione_sociale), i nomi Java restano in inglese come il resto del codice.
 */
@RestController
@RequestMapping("/auth")
public class AuthController {

    static final URI TYPE_CREDENTIALS = URI.create("https://arcade-milano.invalid/errori/credenziali");
    static final URI TYPE_VALIDATION = URI.create("https://arcade-milano.invalid/errori/validazione");

    /** Corpo di POST /auth/login (schema Credenziali). */
    public record LoginRequest(String username, String password) {
    }

    /** Schema EspositoreSintesi. */
    public record ExhibitorView(@JsonProperty("codice") String code,
                                @JsonProperty("ragione_sociale") String companyName) {
    }

    /** Schema Utente: per lo staff espositore è null. */
    public record UserView(@JsonProperty("username") String username,
                           @JsonProperty("ruolo") Role role,
                           @JsonProperty("espositore") ExhibitorView exhibitor) {
    }

    /** Schema Sessione. */
    public record SessionView(@JsonProperty("token") String token,
                              @JsonProperty("scade_il") OffsetDateTime expiresAt,
                              @JsonProperty("utente") UserView user) {
    }

    private final UserDirectory users;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokens;
    private final CurrentUser currentUser;

    /**
     * Hash di una password qualsiasi: quando lo username non esiste si controlla comunque una password,
     * così la risposta non è più veloce e non rivela quali utenti esistono.
     */
    private final String unknownUserHash;

    public AuthController(UserDirectory users, PasswordEncoder passwordEncoder, TokenService tokens,
                          CurrentUser currentUser) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
        this.currentUser = currentUser;
        this.unknownUserHash = passwordEncoder.encode("utente-inesistente");
    }

    @PostMapping(path = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> login(@RequestBody LoginRequest request) {
        List<Map<String, String>> errors = new ArrayList<>();
        if (!StringUtils.hasText(request.username())) {
            errors.add(Map.of("campo", "username", "messaggio", "Obbligatorio"));
        }
        if (!StringUtils.hasText(request.password())) {
            errors.add(Map.of("campo", "password", "messaggio", "Obbligatoria"));
        }
        if (!errors.isEmpty()) {
            ProblemDetail problem = problem(HttpStatus.UNPROCESSABLE_CONTENT, TYPE_VALIDATION, "Dati non validi", null);
            problem.setProperty("errori", errors);
            return response(problem);
        }

        Optional<UserDirectory.RegisteredUser> user = users.find(request.username());
        String hash = user.map(UserDirectory.RegisteredUser::passwordHash).orElse(unknownUserHash);
        boolean passwordMatches = passwordEncoder.matches(request.password(), hash);
        if (user.isEmpty() || !passwordMatches) {
            // Stesso messaggio per utente sconosciuto e password sbagliata.
            return response(problem(HttpStatus.UNAUTHORIZED, TYPE_CREDENTIALS, "Credenziali non valide",
                    "Username o password non corretti."));
        }

        UserDirectory.RegisteredUser found = user.get();
        TokenService.IssuedToken token = tokens.issue(found);
        ExhibitorView exhibitor = found.exhibitor() == null ? null
                : new ExhibitorView(found.exhibitor().code(), found.exhibitor().companyName());
        return ResponseEntity.ok(new SessionView(token.token(), token.expiresAt(),
                new UserView(found.username(), found.role(), exhibitor)));
    }

    /** L'utente del token: il frontend lo usa per sapere chi è collegato e cosa mostrare. */
    @GetMapping("/me")
    public UserView me() {
        ExhibitorView exhibitor = currentUser.exhibitor()
                .map(e -> new ExhibitorView(e.code(), e.companyName()))
                .orElse(null);
        return new UserView(currentUser.username(), currentUser.role(), exhibitor);
    }

    private static ProblemDetail problem(HttpStatus status, URI type, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(type);
        problem.setTitle(title);
        return problem;
    }

    private static ResponseEntity<ProblemDetail> response(ProblemDetail problem) {
        return ResponseEntity.status(problem.getStatus())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }
}
