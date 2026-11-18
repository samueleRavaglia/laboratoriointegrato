package it.arcade.contacts;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.Year;
import java.time.ZoneId;
import java.util.List;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import it.arcade.access.ExhibitorScope;
import it.arcade.security.CurrentUser;

/**
 * GET /portale/contatti/export (POR-09): l'espositore collegato scarica i contatti del suo stand.
 *
 * <p>Tutto passa da {@link ExhibitorScope}: l'espositore viene dal token, il database restituisce solo le sue righe
 * e la regola (consenso sì, nessun minore) sta in portale.esporta_contatti(), la stessa di mart.contatti_stand.
 * La funzione registra anche l'esportazione (core.export_contatti): per questo serve {@code write} e non {@code read}.
 */
@RestController
public class ContactExportController {

    static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);
    private static final ZoneId FAIR_ZONE = ZoneId.of("Europe/Rome");

    private final ExhibitorScope scope;
    private final CurrentUser currentUser;

    public ContactExportController(ExhibitorScope scope, CurrentUser currentUser) {
        this.scope = scope;
        this.currentUser = currentUser;
    }

    private record Export(int edition, String fileTag, List<ContactCsv.Row> rows) {
    }

    @GetMapping("/portale/contatti/export")
    public ResponseEntity<byte[]> export(@RequestParam(name = "edizione", required = false) Integer edizione) {
        String exhibitor = currentUser.exhibitorCode();
        Export export = scope.write(db -> {
            // Senza parametro: l'ultima edizione in cui l'espositore ha uno stand (o l'anno in corso se non ne ha).
            int edition = edizione != null ? edizione : db.sql("SELECT max(edizione) FROM portale.contatti_stand()")
                    .query(Integer.class).optional().orElse(Year.now(FAIR_ZONE).getValue());

            List<String> stands = db.sql("SELECT DISTINCT codice_stand FROM portale.contatti_stand() WHERE edizione = :e")
                    .param("e", edition).query(String.class).list();
            List<ContactCsv.Row> rows = db.sql("""
                    SELECT email, fascia_eta, provincia, interesse, raccolto_il
                    FROM portale.esporta_contatti(CAST(:e AS smallint))
                    """)
                    .param("e", edition)
                    .query((rs, n) -> new ContactCsv.Row(rs.getString("email"), rs.getString("fascia_eta"),
                            rs.getString("provincia"), rs.getString("interesse"),
                            rs.getObject("raccolto_il", OffsetDateTime.class)))
                    .list();
            // Nome del file come nel contratto (contatti-P1-A02-2026.csv); con più stand o nessuno, il codice espositore.
            String tag = stands.size() == 1 ? stands.getFirst() : exhibitor;
            return new Export(edition, tag, rows);
        });

        String fileName = "contatti-" + export.fileTag() + "-" + export.edition() + ".csv";
        return ResponseEntity.ok()
                .contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(fileName).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")   // dati personali: il browser non li tiene in cache
                .body(ContactCsv.write(export.rows()));
    }
}
