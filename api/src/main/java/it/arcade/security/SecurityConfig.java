package it.arcade.security;

import java.nio.charset.StandardCharsets;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import jakarta.servlet.DispatcherType;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.StringUtils;

/**
 * Chi può chiamare cosa (F-14). Le regole seguono gli x-ruoli di api/openapi.yaml:
 * il test SecurityRulesTest le confronta con il contratto, endpoint per endpoint.
 *
 * <p>Due modi di entrare:
 * <ul>
 *   <li>persone (STAFF, ESPOSITORE): login su /auth/login, poi {@code Authorization: Bearer <token>};</li>
 *   <li>servizi (Power Automate, tornelli, app scanner): {@code X-API-Key: <chiave del servizio>}.</li>
 * </ul>
 *
 * <p>Nessuna sessione sul server e nessun cookie: ogni richiesta porta la sua credenziale,
 * quindi la protezione CSRF (che serve con i cookie) non è necessaria.
 */
@Configuration
@EnableConfigurationProperties(SecurityProperties.class)
public class SecurityConfig {

    private static final Logger LOG = LoggerFactory.getLogger(SecurityConfig.class);
    private static final int MIN_SECRET_BYTES = 32;   // HS256 richiede una chiave di almeno 256 bit

    private static final String STAFF = Role.STAFF.name();
    private static final String ESPOSITORE = Role.ESPOSITORE.name();
    private static final String POWER_AUTOMATE = Role.SERVIZIO_POWER_AUTOMATE.name();
    private static final String TORNELLI = Role.SERVIZIO_TORNELLI.name();
    private static final String APP_SCANNER = Role.SERVIZIO_APP_SCANNER.name();

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityProperties properties, SecurityProblems problems,
                                            JwtDecoder jwtDecoder) {
        ApiKeyAuthenticationFilter apiKeyFilter = new ApiKeyAuthenticationFilter(properties.apiKeys(), problems);
        LOG.info("Servizi con una chiave API configurata: {}", apiKeyFilter.enabledServices());

        http
                // Usa il bean corsConfigurationSource di it.arcade.config.CorsConfig
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(apiKeyFilter, BearerTokenAuthenticationFilter.class)
                .oauth2ResourceServer(o -> o
                        .jwt(jwt -> jwt.decoder(jwtDecoder).jwtAuthenticationConverter(roleFromToken()))
                        .authenticationEntryPoint(problems)
                        .accessDeniedHandler(problems))
                .exceptionHandling(e -> e.authenticationEntryPoint(problems).accessDeniedHandler(problems))
                .authorizeHttpRequests(rules -> rules
                        // Passaggi interni di Spring dopo che la richiesta ha già superato i controlli: le pagine di errore
                        // e il secondo giro delle risposte asincrone (lo stream SSE del cruscotto, STF-08).
                        .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.ASYNC).permitAll()

                        // Aperti a tutti
                        .requestMatchers(HttpMethod.GET, "/health").permitAll()
                        .requestMatchers(HttpMethod.POST, "/auth/login").permitAll()
                        // Acquisto dal sito pubblico (il gateway di F-19 non lo espone a Internet)
                        .requestMatchers(HttpMethod.POST, "/biglietti").permitAll()

                        // Persone collegate
                        .requestMatchers(HttpMethod.GET, "/auth/me").hasAnyRole(STAFF, ESPOSITORE)

                        // Scritture dai servizi (D7: la Power Platform scrive solo attraverso l'API)
                        .requestMatchers(HttpMethod.POST, "/contratti", "/pagamenti").hasRole(POWER_AUTOMATE)
                        .requestMatchers(HttpMethod.POST, "/varchi/letture").hasRole(TORNELLI)
                        .requestMatchers(HttpMethod.POST, "/stand/*/scansioni").hasRole(APP_SCANNER)

                        // Letture condivise tra Power Automate e staff
                        .requestMatchers(HttpMethod.GET, "/contratti/*", "/espositori/*").hasAnyRole(POWER_AUTOMATE, STAFF)

                        // Cruscotto e qualità dei dati: solo staff
                        .requestMatchers(HttpMethod.GET, "/cruscotto/**", "/qualita/**").hasRole(STAFF)

                        // Area espositori: solo espositori, e ognuno vede il proprio stand (CurrentUser)
                        .requestMatchers(HttpMethod.GET, "/portale/**").hasRole(ESPOSITORE)
                        // App di scansione allo stand (POR-05): l'espositore registra visite solo al proprio stand
                        .requestMatchers(HttpMethod.POST, "/portale/scansioni").hasRole(ESPOSITORE)

                        // Tutto il resto (percorsi fuori contratto, metodi sbagliati): basta essere autenticati,
                        // poi lo scheletro risponde 404 o 405.
                        .anyRequest().authenticated());
        return http.build();
    }

    /** Il ruolo scritto nel token (claim "ruolo") diventa il ruolo di Spring Security: STAFF → ROLE_STAFF. */
    private static JwtAuthenticationConverter roleFromToken() {
        JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName(TokenService.CLAIM_ROLE);
        roles.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(roles);
        return converter;
    }

    @Bean
    JwtEncoder jwtEncoder(SecurityProperties properties) {
        return NimbusJwtEncoder.withSecretKey(signingKey(properties)).algorithm(MacAlgorithm.HS256).build();
    }

    /** Verifica firma, scadenza ed emittente: un token firmato con un altro segreto o scaduto risponde 401. */
    @Bean
    JwtDecoder jwtDecoder(SecurityProperties properties) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(signingKey(properties))
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(TokenService.ISSUER));
        return decoder;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Senza un segreto valido l'API non parte: meglio fermarsi subito che firmare token deboli. */
    private static SecretKey signingKey(SecurityProperties properties) {
        String secret = properties.jwtSecret();
        if (!StringUtils.hasText(secret) || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("ARCADE_JWT_SECRET mancante o troppo corto: servono almeno "
                    + MIN_SECRET_BYTES + " caratteri (vedi .env.example e api/README.md).");
        }
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }
}
