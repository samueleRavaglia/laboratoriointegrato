package it.arcade.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * L'orologio dell'API, nel fuso della fiera. Chi deve sapere "adesso" (il cruscotto in diretta) lo riceve
 * come dipendenza invece di chiamare l'ora di sistema: un test può sostituirlo con un orologio fermo.
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.system(ZoneId.of("Europe/Rome"));
    }
}
