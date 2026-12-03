package it.arcade.portal;

import java.util.List;
import java.util.function.BiFunction;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import it.arcade.access.ExhibitorScope;
import it.arcade.common.exception.Problems;
import it.arcade.common.validation.FieldError;
import it.arcade.security.CurrentUser;

/**
 * L'area espositori (POR-07). L'espositore è sempre quello del token: nessun parametro della richiesta lo sceglie (D8).
 * Ogni risposta si costruisce dentro una sola transazione dello {@link ExhibitorScope}.
 *
 * <p>Edizione: se la richiesta non la indica si mostra l'ultima in cui l'espositore ha uno stand. Un espositore 2025
 * che entra a dicembre 2026 senza aver rinnovato vede così il suo ultimo anno, invece di un errore.
 */
@Service
public class PortalService {

    static final int FIRST_EDITION = 2024;

    private final ExhibitorScope scope;
    private final PortalRepository repository;
    private final CurrentUser currentUser;

    public PortalService(ExhibitorScope scope, PortalRepository repository, CurrentUser currentUser) {
        this.scope = scope;
        this.repository = repository;
        this.currentUser = currentUser;
    }

    public PortalViews.MyStand myStand(Integer edition) {
        return withStand(edition, (db, s) -> new PortalViews.MyStand(s.edition(),
                currentUser.exhibitor()
                        .map(e -> new PortalViews.Exhibitor(e.code(), e.companyName()))
                        .orElseThrow(),
                new PortalViews.Stand(s.code(), s.hall(), s.squareMeters(), s.position()),
                s.hasScanner()));
    }

    public PortalViews.Visits visits(Integer edition) {
        return withStand(edition, (db, s) -> new PortalViews.Visits(s.edition(), s.code(), s.hasScanner(),
                repository.visitsTotal(db, s.edition(), s.code()).orElse(null),
                repository.visitsByDay(db, s.edition(), s.code()),
                repository.visitsByHour(db, s.edition(), s.code())));
    }

    public PortalViews.Comparison comparison(Integer edition) {
        return withStand(edition, (db, s) -> new PortalViews.Comparison(s.edition(), s.hall(), s.code(),
                repository.comparison(db, s.edition(), s.code())));
    }

    public PortalViews.Contacts contacts(Integer edition) {
        return withStand(edition, (db, s) -> {
            PortalRepository.ContactTotals totals = repository.contactTotals(db, s.edition(), s.code())
                    .orElse(new PortalRepository.ContactTotals(null, null, null, null));
            return new PortalViews.Contacts(s.edition(), s.code(), s.hasScanner(),
                    totals.collected(), totals.exportable(), totals.minors(), totals.withoutConsent(),
                    repository.contactProfile(db, s.edition(), s.code()));
        });
    }

    public PortalViews.Summary summary(Integer edition) {
        return withStand(edition, (db, s) -> repository.summary(db, s.edition()).orElseThrow(
                () -> Problems.notFound("Nessun riepilogo per l'edizione " + s.edition() + ".")));
    }

    /** Trova lo stand dell'edizione chiesta (o dell'ultima) e costruisce la risposta nella stessa transazione. */
    private <T> T withStand(Integer edition, BiFunction<JdbcClient, PortalRepository.StandRow, T> answer) {
        if (edition != null && edition < FIRST_EDITION) {
            throw Problems.invalid("Edizione non valida.",
                    List.of(new FieldError("edizione", "La prima edizione è il " + FIRST_EDITION + ".")));
        }
        return scope.read(db -> {
            List<PortalRepository.StandRow> stands = repository.stands(db);
            PortalRepository.StandRow stand = stands.stream()
                    .filter(s -> edition == null || s.edition() == edition)
                    .findFirst()
                    .orElseThrow(() -> Problems.notFound(edition == null
                            ? "Nessuno stand per questo espositore."
                            : "Nessuno stand per questo espositore nel " + edition + "."));
            return answer.apply(db, stand);
        });
    }
}
