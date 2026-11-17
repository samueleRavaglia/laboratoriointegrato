package it.arcade.security;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/**
 * Crea il token JWT dopo un login riuscito.
 *
 * <p>Il token contiene chi è l'utente (sub), il suo ruolo e, per un espositore, il suo codice:
 * è firmato con il segreto del server, quindi il browser non può cambiarlo senza invalidarlo.
 * È per questo che le letture del portale prendono l'espositore dal token e mai da un parametro.
 */
@Service
public class TokenService {

    static final String ISSUER = "arcade-milano-api";
    static final String CLAIM_ROLE = "ruolo";
    static final String CLAIM_EXHIBITOR = "espositore";
    static final String CLAIM_EXHIBITOR_CODE = "codice";
    static final String CLAIM_EXHIBITOR_NAME = "ragione_sociale";

    /** Le date mostrate a chi usa l'API sono nel fuso della fiera (docs/architettura.md). */
    private static final ZoneId FAIR_ZONE = ZoneId.of("Europe/Rome");

    /** Il token e la sua scadenza, come nello schema Sessione del contratto. */
    public record IssuedToken(String token, OffsetDateTime expiresAt) {
    }

    private final JwtEncoder encoder;
    private final SecurityProperties properties;

    public TokenService(JwtEncoder encoder, SecurityProperties properties) {
        this.encoder = encoder;
        this.properties = properties;
    }

    public IssuedToken issue(UserDirectory.RegisteredUser user) {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);   // nel JWT le date sono in secondi
        Instant expiresAt = now.plus(properties.tokenDuration());

        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(user.username())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .claim(CLAIM_ROLE, user.role().name());
        if (user.exhibitor() != null) {
            Map<String, Object> exhibitor = new LinkedHashMap<>();
            exhibitor.put(CLAIM_EXHIBITOR_CODE, user.exhibitor().code());
            exhibitor.put(CLAIM_EXHIBITOR_NAME, user.exhibitor().companyName());
            claims.claim(CLAIM_EXHIBITOR, exhibitor);
        }

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
        return new IssuedToken(token, OffsetDateTime.ofInstant(expiresAt, FAIR_ZONE));
    }
}
