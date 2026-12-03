package it.arcade.portal;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Le query dell'area espositori. Ogni metodo riceve il JdbcClient dello {@link it.arcade.access.ExhibitorScope}:
 * la transazione gira con il ruolo arcade_portale e legge solo le funzioni portale.*, che restituiscono le righe
 * dell'espositore del token. Una query su mart o core qui fallirebbe con "permission denied" (POR-08).
 *
 * <p>Nessuna formula: le somme per giorno e il totale sono somme delle righe orarie della vista (D-API-7).
 */
@Repository
public class PortalRepository {

    /** Lo stand di un'edizione, con la presenza dello scanner (A16). */
    public record StandRow(int edition, String code, String hall, BigDecimal squareMeters, String position, boolean hasScanner) {
    }

    /** Le edizioni dell'espositore, dalla più recente: senza edizione nella richiesta si mostra l'ultima. */
    public List<StandRow> stands(JdbcClient db) {
        return db.sql("""
                SELECT edizione, codice_stand, padiglione, mq, posizione, con_scanner
                FROM portale.stand_espositore()
                ORDER BY edizione DESC, codice_stand
                """)
                .query((rs, n) -> new StandRow(rs.getInt("edizione"), rs.getString("codice_stand"), rs.getString("padiglione"),
                        rs.getBigDecimal("mq"), rs.getString("posizione"), rs.getBoolean("con_scanner")))
                .list();
    }

    public List<PortalViews.Hour> visitsByHour(JdbcClient db, int edition, String stand) {
        return db.sql("""
                SELECT data, giorno_fiera, ora, visite
                FROM portale.visite_stand_oraria()
                WHERE edizione = :e AND codice_stand = :s
                ORDER BY data, ora
                """)
                .param("e", edition).param("s", stand)
                .query((rs, n) -> new PortalViews.Hour(rs.getObject("data", LocalDate.class),
                        rs.getObject("giorno_fiera", Integer.class), rs.getInt("ora"), rs.getObject("visite", Integer.class)))
                .list();
    }

    /** Somma per giorno delle righe orarie; null se il giorno non ha nessuna ora con dati. */
    public List<PortalViews.Day> visitsByDay(JdbcClient db, int edition, String stand) {
        return db.sql("""
                SELECT data, giorno_fiera, sum(visite)::int AS visite
                FROM portale.visite_stand_oraria()
                WHERE edizione = :e AND codice_stand = :s
                GROUP BY data, giorno_fiera
                ORDER BY data
                """)
                .param("e", edition).param("s", stand)
                .query((rs, n) -> new PortalViews.Day(rs.getObject("data", LocalDate.class),
                        rs.getObject("giorno_fiera", Integer.class), rs.getObject("visite", Integer.class)))
                .list();
    }

    /** Totale dell'edizione; vuoto se nessuna ora ha dati (stand senza scanner). */
    public Optional<Integer> visitsTotal(JdbcClient db, int edition, String stand) {
        return db.sql("""
                SELECT sum(visite)::int FROM portale.visite_stand_oraria()
                WHERE edizione = :e AND codice_stand = :s
                """)
                .param("e", edition).param("s", stand)
                .query((rs, n) -> rs.getObject(1, Integer.class))
                .list().stream().filter(v -> v != null).findFirst();
    }

    public List<PortalViews.ComparisonHour> comparison(JdbcClient db, int edition, String stand) {
        return db.sql("""
                SELECT data, giorno_fiera, ora, visite, media_padiglione, stand_nel_campione::int AS stand_nel_campione
                FROM portale.confronto_padiglione_stand()
                WHERE edizione = :e AND codice_stand = :s
                ORDER BY data, ora
                """)
                .param("e", edition).param("s", stand)
                .query((rs, n) -> new PortalViews.ComparisonHour(rs.getObject("data", LocalDate.class),
                        rs.getObject("giorno_fiera", Integer.class), rs.getInt("ora"), rs.getObject("visite", Integer.class),
                        rs.getBigDecimal("media_padiglione"), rs.getInt("stand_nel_campione")))
                .list();
    }

    public record ContactTotals(Integer collected, Integer exportable, Integer minors, Integer withoutConsent) {
    }

    public Optional<ContactTotals> contactTotals(JdbcClient db, int edition, String stand) {
        return db.sql("""
                SELECT contatti_raccolti::int, contatti_esportabili::int, contatti_minori::int, contatti_senza_consenso::int
                FROM portale.contatti_stand()
                WHERE edizione = :e AND codice_stand = :s
                """)
                .param("e", edition).param("s", stand)
                .query((rs, n) -> new ContactTotals(rs.getObject(1, Integer.class), rs.getObject(2, Integer.class),
                        rs.getObject(3, Integer.class), rs.getObject(4, Integer.class)))
                .optional();
    }

    /** Il riepilogo post-fiera dell'edizione: tutti i numeri arrivano già calcolati da mart.riepilogo_espositore. */
    public Optional<PortalViews.Summary> summary(JdbcClient db, int edition) {
        return db.sql("""
                SELECT visite, visite_anno_prima, differenza_pct, momento_data, momento_ora, momento_visite,
                       contatti_esportabili, prelazione
                FROM portale.riepilogo_espositore()
                WHERE edizione = :e
                """)
                .param("e", edition)
                .query((rs, n) -> {
                    LocalDate day = rs.getObject("momento_data", LocalDate.class);
                    PortalViews.BestMoment best = day == null ? null
                            : new PortalViews.BestMoment(day, rs.getInt("momento_ora"), rs.getInt("momento_visite"));
                    return new PortalViews.Summary(edition, rs.getObject("visite", Integer.class),
                            rs.getObject("visite_anno_prima", Integer.class), rs.getBigDecimal("differenza_pct"), best,
                            rs.getObject("contatti_esportabili", Integer.class),
                            new PortalViews.Renewal(rs.getBoolean("prelazione"), null));
                })
                .optional();
    }

    /** Profilo per fascia d'età e provincia; le celle sotto soglia sono già raccolte in "altre" o oscurate dalla vista. */
    public List<PortalViews.ProfileCell> contactProfile(JdbcClient db, int edition, String stand) {
        return db.sql("""
                SELECT dimensione, valore, contatti::int AS contatti, oscurato
                FROM portale.contatti_stand_profilo()
                WHERE edizione = :e AND codice_stand = :s
                ORDER BY dimensione, valore = 'altre', contatti DESC NULLS LAST, valore
                """)
                .param("e", edition).param("s", stand)
                .query((rs, n) -> new PortalViews.ProfileCell(rs.getString("dimensione"), rs.getString("valore"),
                        rs.getObject("contatti", Integer.class), rs.getBoolean("oscurato")))
                .list();
    }
}
