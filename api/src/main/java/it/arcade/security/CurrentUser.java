package it.arcade.security;

import java.util.Map;
import java.util.Optional;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Chi sta facendo la richiesta, letto dal token JWT già verificato da Spring Security.
 *
 * <p>Regola D8: le letture del portale filtrano sempre su {@link #exhibitorCode()}, mai su un
 * codice espositore passato nell'URL o nel corpo. Il token è firmato dal server, quindi
 * un espositore non può farsi passare per un altro.
 */
@Component
public class CurrentUser {

    public String username() {
        return token().getSubject();
    }

    public Role role() {
        return Role.valueOf(token().getClaimAsString(TokenService.CLAIM_ROLE));
    }

    /** L'espositore del token; vuoto per lo staff. */
    public Optional<SecurityProperties.Exhibitor> exhibitor() {
        Map<String, Object> claim = token().getClaimAsMap(TokenService.CLAIM_EXHIBITOR);
        if (claim == null) {
            return Optional.empty();
        }
        return Optional.of(new SecurityProperties.Exhibitor(
                (String) claim.get(TokenService.CLAIM_EXHIBITOR_CODE),
                (String) claim.get(TokenService.CLAIM_EXHIBITOR_NAME)));
    }

    /**
     * Il codice dell'espositore collegato (per esempio ESP042). Da usare in ogni endpoint /portale.
     * Se chi chiama non è un espositore, la richiesta si ferma con 403.
     */
    public String exhibitorCode() {
        if (role() != Role.ESPOSITORE) {
            throw new AccessDeniedException("Solo un ESPOSITORE ha un espositore nel token");
        }
        return exhibitor()
                .map(SecurityProperties.Exhibitor::code)
                .orElseThrow(() -> new AccessDeniedException("Token ESPOSITORE senza codice espositore"));
    }

    private static Jwt token() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwt) {
            return jwt.getToken();
        }
        throw new AuthenticationCredentialsNotFoundException("La richiesta non ha un token JWT");
    }
}
