package it.arcade.config;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * L'orologio dell'API, nel fuso della fiera. Chi deve sapere "adesso" (il cruscotto in diretta) lo riceve
 * come dipendenza invece di chiamare l'ora di sistema: un test può sostituirlo con un orologio fermo.
 *
 * <p>E' un {@link FairClock}: l'ora vera, oppure quella del simulatore di giornata se nel database
 * c'e' una simulazione in corso (mart.simulazione, STF-07).
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock(JdbcClient jdbc) {
        return new FairClock(Clock.system(ZoneId.of("Europe/Rome")), () -> jdbc.sql("""
                        SELECT inizio_reale, inizio_simulato, velocita, fine_simulata FROM mart.simulazione
                        """)
                .query((rs, n) -> new FairClock.Simulation(
                        rs.getObject("inizio_reale", OffsetDateTime.class).toInstant(),
                        rs.getObject("inizio_simulato", OffsetDateTime.class).toInstant(),
                        rs.getDouble("velocita"),
                        endOrNull(rs.getObject("fine_simulata", OffsetDateTime.class))))
                .optional());
    }

    private static java.time.Instant endOrNull(OffsetDateTime end) {
        return end == null ? null : end.toInstant();
    }
}
