package it.arcade.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

/** L'orologio della fiera (STF-07): ora vera, oppure ora simulata con la formula del simulatore. */
class FairClockTest {

    private static final Instant REAL_START = Instant.parse("2026-11-26T15:00:00Z");
    private static final Instant SIMULATED_START = Instant.parse("2026-12-19T08:00:00Z");   // 9:00 a Roma

    @Test
    void withoutASimulationItIsTheRealTime() {
        Clock system = Clock.fixed(REAL_START, ZoneOffset.UTC);
        assertThat(new FairClock(system, Optional::empty).instant()).isEqualTo(REAL_START);
        assertThat(new FairClock(system, Optional::empty).simulated()).isFalse();
    }

    @Test
    void aSimulationRunsFasterFromItsStart() {
        // 10 secondi reali dopo la partenza, a velocità 60: 10 minuti simulati dopo le 9:00
        Clock system = Clock.fixed(REAL_START.plusSeconds(10), ZoneOffset.UTC);
        FairClock clock = new FairClock(system, () -> Optional.of(new FairClock.Simulation(REAL_START, SIMULATED_START, 60, null)));
        assertThat(clock.simulated()).isTrue();
        assertThat(clock.instant()).isEqualTo(SIMULATED_START.plusSeconds(600));
    }

    @Test
    void aChangedZoneKeepsTheSimulation() {
        Clock system = Clock.fixed(REAL_START.plusSeconds(10), ZoneOffset.UTC);
        FairClock clock = new FairClock(system, () -> Optional.of(new FairClock.Simulation(REAL_START, SIMULATED_START, 60, null)));
        Clock rome = clock.withZone(ZoneId.of("Europe/Rome"));
        assertThat(rome.getZone()).isEqualTo(ZoneId.of("Europe/Rome"));
        assertThat(rome.instant()).isEqualTo(SIMULATED_START.plusSeconds(600));
    }

    @Test
    void theSimulatedClockStopsAtTheEndOfTheDay() {
        // un'ora reale a velocita' 60 sarebbero 60 ore: l'orologio si ferma alla chiusura invece di passare al giorno dopo
        Instant closing = Instant.parse("2026-12-19T18:00:00Z");   // 19:00 a Roma
        Clock system = Clock.fixed(REAL_START.plusSeconds(3600), ZoneOffset.UTC);
        FairClock clock = new FairClock(system, () -> Optional.of(new FairClock.Simulation(REAL_START, SIMULATED_START, 60, closing)));
        assertThat(clock.instant()).isEqualTo(closing);
    }

    @Test
    void withoutTheDatabaseItFallsBackToTheRealTime() {
        Clock system = Clock.fixed(REAL_START, ZoneOffset.UTC);
        FairClock clock = new FairClock(system, () -> {
            throw new IllegalStateException("database spento");
        });
        assertThat(clock.instant()).isEqualTo(REAL_START);
    }

    @Test
    void theStateIsReadAtMostOnceEveryTwoSeconds() {
        AtomicInteger reads = new AtomicInteger();
        Clock system = Clock.fixed(REAL_START, ZoneOffset.UTC);
        FairClock clock = new FairClock(system, () -> {
            reads.incrementAndGet();
            return Optional.empty();
        });
        clock.instant();
        clock.instant();
        clock.simulated();
        assertThat(reads).hasValue(1);
    }
}
