package it.arcade.config;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * L'orologio della fiera: l'ora vera, oppure l'ora del simulatore di giornata quando e' attivo (STF-07).
 *
 * <p>Il simulatore (scripts/simula-giornata.sh) scrive nel database quando e' partito, da che ora simulata e a che
 * velocita'. L'ora simulata si calcola sempre dall'ora vera:
 * {@code inizio_simulato + (adesso - inizio_reale) x velocita}, che si ferma a fine giornata (la chiusura) invece di
 * passare al giorno dopo, vuoto. Simulatore e API non devono quindi parlarsi:
 * usano la stessa formula sugli stessi tre numeri.
 *
 * <p>Lo stato si rilegge al massimo ogni {@link #REFRESH}: una richiesta del cruscotto chiede l'ora piu' volte e non
 * deve interrogare il database ogni volta. Se il database non risponde vale l'ora vera.
 */
public class FairClock extends Clock {

    static final Duration REFRESH = Duration.ofSeconds(2);

    /** Una simulazione in corso. velocita = secondi simulati per ogni secondo reale; simulatedEnd puo' mancare. */
    public record Simulation(Instant realStart, Instant simulatedStart, double speed, Instant simulatedEnd) {
        Instant at(Instant realNow) {
            long elapsedMillis = Duration.between(realStart, realNow).toMillis();
            Instant simulated = simulatedStart.plusMillis(Math.round(elapsedMillis * speed));
            return simulatedEnd != null && simulated.isAfter(simulatedEnd) ? simulatedEnd : simulated;
        }
    }

    /** Stato condiviso tra le copie dell'orologio create da withZone. */
    static final class State {
        private final Clock system;
        private final Supplier<Optional<Simulation>> source;
        private Instant readAt = Instant.MIN;
        private Optional<Simulation> current = Optional.empty();

        State(Clock system, Supplier<Optional<Simulation>> source) {
            this.system = system;
            this.source = source;
        }

        synchronized Optional<Simulation> simulation() {
            Instant now = system.instant();
            if (Duration.between(readAt, now).compareTo(REFRESH) >= 0) {
                try {
                    current = source.get();
                } catch (RuntimeException databaseUnavailable) {
                    current = Optional.empty();   // senza database vale l'ora vera
                }
                readAt = now;
            }
            return current;
        }
    }

    private final State state;
    private final ZoneId zone;

    public FairClock(Clock system, Supplier<Optional<Simulation>> source) {
        this(new State(system, source), system.getZone());
    }

    private FairClock(State state, ZoneId zone) {
        this.state = state;
        this.zone = zone;
    }

    /** true se l'ora che si sta usando e' quella del simulatore. */
    public boolean simulated() {
        return state.simulation().isPresent();
    }

    @Override
    public Instant instant() {
        Instant real = state.system.instant();
        return state.simulation().map(s -> s.at(real)).orElse(real);
    }

    @Override
    public ZoneId getZone() {
        return zone;
    }

    @Override
    public Clock withZone(ZoneId newZone) {
        return newZone.equals(zone) ? this : new FairClock(state, newZone);
    }
}
