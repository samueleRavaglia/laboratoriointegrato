package it.arcade.portal;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import it.arcade.common.exception.Problems;
import it.arcade.common.validation.FieldError;
import it.arcade.standvisits.StandScanResult;
import it.arcade.standvisits.StandScanService;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * POST /portale/scansioni (POR-05): l'app di scansione allo stand dell'area espositori. L'espositore collegato
 * registra una visita al <b>proprio</b> stand: lo stand viene dal token (come le letture del portale, D8), non dalla
 * richiesta. Poi la scansione segue la stessa strada di POST /stand/{codice}/scansioni, con le stesse tutele su
 * minori e consenso (core.registra_scansione).
 *
 * <p>Se la pagina non manda l'ora, vale quella dell'API (FairClock). Durante il simulatore l'ora è un giorno di fiera
 * di un'altra edizione: la visita va allo stesso giorno e alla stessa ora della fiera dell'edizione dello stand, così
 * il riepilogo dell'espositore la mostra nel giorno giusto.
 */
@RestController
public class PortalScanController {

    private final PortalService portal;
    private final StandScanService scans;
    private final JdbcClient jdbc;
    private final Clock clock;

    public PortalScanController(PortalService portal, StandScanService scans, JdbcClient jdbc, Clock clock) {
        this.portal = portal;
        this.scans = scans;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @PostMapping(path = "/portale/scansioni", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<StandScanResult> register(@RequestBody JsonNode body) {
        if (body == null || !body.isObject()) {
            throw Problems.invalid("La scansione non è valida.",
                    List.of(new FieldError("scansione", "Deve essere un oggetto JSON")));
        }
        ObjectNode scan = ((ObjectNode) body).deepCopy();
        JsonNode e = scan.get("edizione");
        Integer edition = e != null && e.isIntegralNumber() && e.canConvertToInt() ? e.intValue() : null;

        PortalViews.MyStand mine = portal.myStand(edition);
        scan.put("edizione", mine.edition());
        JsonNode when = scan.get("scansionata_il");
        if (when == null || when.isNull() || (when.isString() && when.stringValue().isBlank())) {
            scan.put("scansionata_il", fairMoment(mine.edition()).toString());
        }

        StandScanService.Result result = scans.register(mine.stand().code(), scan);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.scan());
    }

    /** L'ora dell'API; se cade in un giorno di fiera di un'altra edizione, lo stesso giorno di fiera dell'edizione. */
    OffsetDateTime fairMoment(int edition) {
        OffsetDateTime now = OffsetDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
        if (now.getYear() == edition) {
            return now;
        }
        Integer shiftDays = jdbc.sql("""
                        SELECT target.data_inizio - source.data_inizio
                        FROM core.edizione source, core.edizione target
                        WHERE source.anno = :anno_ora AND target.anno = :edizione
                          AND CAST(:giorno AS date) BETWEEN source.data_inizio AND source.data_fine
                        """)
                .param("anno_ora", now.getYear())
                .param("edizione", edition)
                .param("giorno", now.toLocalDate())
                .query(Integer.class)
                .optional()
                .orElse(null);
        return shiftDays == null ? now : now.plusDays(shiftDays);
    }
}
