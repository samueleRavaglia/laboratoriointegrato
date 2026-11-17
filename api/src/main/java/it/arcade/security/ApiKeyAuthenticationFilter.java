package it.arcade.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Autentica i servizi (Power Automate, tornelli, app scanner) con l'header X-API-Key.
 *
 * <p>Ogni servizio ha la sua chiave, quindi il suo ruolo: la chiave dei tornelli non può creare
 * contratti. Una chiave sconosciuta risponde subito 401. Senza l'header il filtro non fa nulla
 * e la richiesta prosegue verso il controllo del token JWT.
 *
 * <p>Non è un {@code @Component}: lo crea {@link SecurityConfig}, così Spring Boot non lo registra
 * una seconda volta come filtro del server.
 */
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-API-Key";

    /** Hash SHA-256 della chiave → ruolo del servizio. Le chiavi in chiaro non restano in memoria qui. */
    private final Map<String, Role> roleByKeyHash = new LinkedHashMap<>();
    private final AuthenticationEntryPoint entryPoint;
    private final SecurityContextHolderStrategy contextHolder = SecurityContextHolder.getContextHolderStrategy();

    public ApiKeyAuthenticationFilter(SecurityProperties.ApiKeys keys, AuthenticationEntryPoint entryPoint) {
        this.entryPoint = entryPoint;
        register(keys.powerAutomate(), Role.SERVIZIO_POWER_AUTOMATE);
        register(keys.turnstiles(), Role.SERVIZIO_TORNELLI);
        register(keys.standScanner(), Role.SERVIZIO_APP_SCANNER);
    }

    /** I ruoli dei servizi che hanno una chiave configurata (per il log di avvio). */
    public List<Role> enabledServices() {
        return List.copyOf(roleByKeyHash.values());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String key = request.getHeader(HEADER);
        if (key == null) {
            chain.doFilter(request, response);
            return;
        }
        if (request.getHeader(HttpHeaders.AUTHORIZATION) != null) {
            entryPoint.commence(request, response,
                    new BadCredentialsException("Usa una sola credenziale: X-API-Key oppure Authorization, non entrambe."));
            return;
        }
        Role role = roleByKeyHash.get(sha256(key));
        if (role == null) {
            entryPoint.commence(request, response, new BadCredentialsException("Chiave API non valida."));
            return;
        }

        SecurityContext context = contextHolder.createEmptyContext();
        context.setAuthentication(new PreAuthenticatedAuthenticationToken(
                role.name(), null, List.of(new SimpleGrantedAuthority(role.authority()))));
        contextHolder.setContext(context);
        chain.doFilter(request, response);
    }

    private void register(String key, Role role) {
        if (!StringUtils.hasText(key)) {
            return;   // chiave vuota = servizio disattivato
        }
        if (roleByKeyHash.putIfAbsent(sha256(key), role) != null) {
            throw new IllegalStateException("Due servizi hanno la stessa chiave API: ogni servizio deve avere la sua.");
        }
    }

    /**
     * Confrontare gli hash (sempre 32 byte) con una ricerca in mappa evita di confrontare
     * la chiave ricevuta con quelle vere carattere per carattere.
     */
    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 non disponibile", e);
        }
    }
}
