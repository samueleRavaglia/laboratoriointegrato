package it.arcade.config;

import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Permette al frontend in sviluppo (cruscotto e area espositori) di chiamare l'API
 * da un'altra porta. Le origini ammesse stanno in application.properties.
 *
 * <p>È un CorsConfigurationSource, non una regola di Spring MVC, perché lo usa Spring Security
 * (SecurityConfig): la richiesta preliminare del browser (OPTIONS) non porta credenziali e deve
 * ricevere risposta prima dei controlli su token e chiavi.
 */
@Configuration
public class CorsConfig {

    @Bean
    CorsConfigurationSource corsConfigurationSource(@Value("${arcade.cors.allowed-origins}") String[] allowedOrigins) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(Arrays.asList(allowedOrigins));
        config.setAllowedMethods(List.of("GET", "POST"));
        config.setAllowedHeaders(List.of("*"));   // comprende Authorization e X-API-Key
        config.setExposedHeaders(List.of(HttpHeaders.LOCATION));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
