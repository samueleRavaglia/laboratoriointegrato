package it.arcade.security;

import java.io.IOException;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

/**
 * Le risposte 401 e 403 nel formato del contratto (application/problem+json, come
 * NonAutenticato e NonAutorizzato in api/openapi.yaml).
 *
 * <p>Servono perché questi errori nascono nei filtri di Spring Security, prima di arrivare
 * a un controller: senza questa classe la risposta sarebbe vuota o in un formato diverso.
 */
@Component
public class SecurityProblems implements AuthenticationEntryPoint, AccessDeniedHandler {

    static final URI TYPE_UNAUTHENTICATED = URI.create("https://arcade-milano.invalid/errori/non-autenticato");
    static final URI TYPE_FORBIDDEN = URI.create("https://arcade-milano.invalid/errori/non-autorizzato");

    private final JsonMapper json;

    public SecurityProblems(JsonMapper json) {
        this.json = json;
    }

    /** 401: nessuna credenziale, oppure chiave o token non validi. */
    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
            throws IOException {
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        write(response, HttpStatus.UNAUTHORIZED, TYPE_UNAUTHENTICATED, "Autenticazione richiesta",
                unauthenticatedDetail(exception));
    }

    /** 403: credenziali valide, ma il ruolo non permette questa operazione. */
    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException exception)
            throws IOException {
        String detail = "Il ruolo " + currentRoles() + " non può usare " + request.getMethod() + " "
                + request.getRequestURI().substring(request.getContextPath().length()) + ".";
        write(response, HttpStatus.FORBIDDEN, TYPE_FORBIDDEN, "Operazione non permessa", detail);
    }

    private static String unauthenticatedDetail(AuthenticationException exception) {
        if (exception instanceof OAuth2AuthenticationException) {
            return "Token non valido o scaduto: rifai il login.";
        }
        if (exception instanceof BadCredentialsException) {
            return exception.getMessage();   // messaggi scritti da ApiKeyAuthenticationFilter
        }
        return "Serve un token (Authorization: Bearer …) oppure una chiave nell'header X-API-Key.";
    }

    private static String currentRoles() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return "anonimo";
        }
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(name -> name != null && name.startsWith("ROLE_"))
                .map(name -> name.substring("ROLE_".length()))
                .collect(Collectors.joining(", "));
    }

    /** Stessi campi di ProblemDetail (RFC 9457), scritti a mano: qui non passa il convertitore di Spring MVC. */
    private void write(HttpServletResponse response, HttpStatus status, URI type, String title, String detail)
            throws IOException {
        Map<String, Object> problem = new LinkedHashMap<>();
        problem.put("type", type.toString());
        problem.put("title", title);
        problem.put("status", status.value());
        problem.put("detail", detail);
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        json.writeValue(response.getOutputStream(), problem);
    }
}
