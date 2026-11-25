package it.arcade.analytics;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Letture del cruscotto dalle viste mart (F-18). Nessuna formula di KPI qui: i conteggi vengono da
 * mart.presenza_stimata, mart.ingressi_quarto_ora, mart.ingressi_orari, mart.tentativi_non_validi e
 * mart.visite_stand_oraria. Le query scelgono il momento giusto, sommano le righe delle viste e calcolano
 * solo la variazione percentuale sull'anno prima, che il contratto chiede già pronta.
 *
 * <p>L'utenza arcade_api legge mart con il ruolo arcade_mart_lettura (F-20): niente accesso diretto a core.
 * Parametri comuni: :e edizione, :d giorno, :rif istante di riferimento (adesso, o la chiusura per un giorno passato).
 */
@Repository
public class DashboardRepository {

    private final JdbcClient jdbc;

    public DashboardRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Presenza stimata all'ultimo istante non successivo a :rif, per padiglione e TOTALE, con il confronto. */
    public record PresenceRow(String hall, int value, OffsetDateTime at, Integer stayMinutes, BigDecimal changePct) {
    }

    /** Un varco con i numeri del suo padiglione e della fiera intera (finestre sulle stesse righe). */
    public record GateRow(String hall, String hallName, String gate, int entriesLastHour, int lastQuarter,
                          int hallEntries, int totalEntries, int totalLastQuarter, BigDecimal totalChangePct,
                          boolean hasClosedQuarter, OffsetDateTime lastPassageAt) {
    }

    public record Attempts(int antipassback, int unknownCode, int rejected) {
    }

    /** max(...) senza righe restituisce una riga con NULL: qui diventa un Optional vuoto. */
    private static <T> Optional<T> firstNonNull(List<T> values) {
        return values.stream().filter(Objects::nonNull).findFirst();
    }

    public Optional<Integer> fairDay(int edition, LocalDate date) {
        return jdbc.sql("SELECT giorno_fiera::int FROM mart.giorno_fiera WHERE edizione = :e AND data = :d")
                .param("e", edition).param("d", date)
                .query(Integer.class).optional();
    }

    /** Lo stesso giorno di fiera dell'edizione precedente (venerdi' con venerdi'), se esiste. */
    public Optional<LocalDate> sameDayLastYear(int edition, LocalDate date) {
        return jdbc.sql("""
                SELECT prima.data
                FROM mart.giorno_fiera oggi
                JOIN mart.giorno_fiera prima ON prima.edizione = oggi.edizione - 1 AND prima.giorno_fiera = oggi.giorno_fiera
                WHERE oggi.edizione = :e AND oggi.data = :d
                """)
                .param("e", edition).param("d", date)
                .query(LocalDate.class).optional();
    }

    /** L'ultimo istante della giornata nelle viste (la chiusura): per un giorno passato il cruscotto mostra i numeri finali. */
    public Optional<OffsetDateTime> dayEnd(int edition, LocalDate date) {
        return firstNonNull(jdbc.sql("""
                SELECT max(istante) FROM mart.presenza_stimata
                WHERE edizione = :e AND data = :d AND padiglione = 'TOTALE'
                """)
                .param("e", edition).param("d", date)
                .query((rs, n) -> rs.getObject(1, OffsetDateTime.class)).list());
    }

    /** L'ultimo istante della stima (ogni 15 minuti) non successivo a :rif; vuoto prima dell'apertura. */
    public Optional<OffsetDateTime> lastPresenceInstant(int edition, LocalDate date, OffsetDateTime reference) {
        return firstNonNull(jdbc.sql("""
                SELECT max(istante) FROM mart.presenza_stimata
                WHERE edizione = :e AND data = :d AND padiglione = 'TOTALE' AND istante <= :rif
                """)
                .param("e", edition).param("d", date).param("rif", reference)
                .query((rs, n) -> rs.getObject(1, OffsetDateTime.class)).list());
    }

    /**
     * Presenza stimata a un istante esatto, per padiglione e TOTALE, con la variazione sullo stesso istante dell'anno
     * prima (:ip, nullo se l'anno prima non ha quel giorno di fiera). Gli istanti arrivano come costanti: la vista
     * calcola la stima solo per quelle righe. Con un join sull'istante la calcolerebbe per tutto il giorno (secondi).
     */
    public List<PresenceRow> presence(int edition, LocalDate date, OffsetDateTime at, LocalDate lastYearDate,
                                      OffsetDateTime lastYearAt) {
        return jdbc.sql("""
                SELECT o.padiglione,
                       o.presenza_stimata::int AS valore,
                       o.istante,
                       o.permanenza_minuti,
                       round(100.0 * (o.presenza_stimata - pr.presenza_stimata) / nullif(pr.presenza_stimata, 0), 1)
                           AS confronto_pct
                FROM (SELECT padiglione, presenza_stimata, istante, permanenza_minuti FROM mart.presenza_stimata
                      WHERE edizione = :e AND data = :d AND istante = :i) o
                LEFT JOIN (SELECT padiglione, presenza_stimata FROM mart.presenza_stimata
                           WHERE edizione = CAST(:e AS int) - 1 AND data = CAST(:dp AS date) AND istante = CAST(:ip AS timestamptz)) pr
                       ON pr.padiglione = o.padiglione
                """)
                .param("e", edition).param("d", date).param("i", at)
                .param("dp", lastYearDate).param("ip", lastYearAt)
                .query((rs, n) -> new PresenceRow(
                        rs.getString("padiglione"),
                        rs.getInt("valore"),
                        rs.getObject("istante", OffsetDateTime.class),
                        rs.getObject("permanenza_minuti", Integer.class),
                        rs.getBigDecimal("confronto_pct")))
                .list();
    }

    /** Inizio dell'ultimo quarto d'ora chiuso prima di :rif, nell'orario di apertura; vuoto prima delle 9:15. */
    public Optional<OffsetDateTime> lastClosedQuarter(int edition, LocalDate date, OffsetDateTime reference) {
        return firstNonNull(jdbc.sql("""
                SELECT max(inizio) FROM mart.ingressi_quarto_ora
                WHERE edizione = :e AND data = :d AND inizio + interval '15 minutes' <= :rif
                """)
                .param("e", edition).param("d", date).param("rif", reference)
                .query((rs, n) -> rs.getObject(1, OffsetDateTime.class)).list());
    }

    /**
     * Ingressi per varco dalla vista a quarti d'ora. :q è l'inizio dell'ultimo quarto d'ora chiuso (nullo prima delle 9:15),
     * :qp lo stesso orario nello stesso giorno di fiera dell'anno prima (nullo se non c'è):
     * - ingressi di oggi: tutti i quarti iniziati, quello in corso compreso (il numero sale in diretta);
     * - ultima ora: gli ultimi quattro quarti chiusi;
     * - confronto con l'anno prima: cumulato all'ultimo quarto chiuso, stesso giorno di fiera e stessa ora.
     */
    public List<GateRow> gates(int edition, LocalDate date, OffsetDateTime reference, OffsetDateTime lastClosed,
                               LocalDate lastYearDate, OffsetDateTime lastYearClosed) {
        return jdbc.sql("""
                WITH oggi AS (
                    SELECT i.padiglione, i.varco,
                           coalesce(sum(i.ingressi) FILTER (WHERE i.inizio <= :rif), 0) AS ingressi_oggi,
                           coalesce(sum(i.ingressi) FILTER (WHERE i.inizio <= CAST(:q AS timestamptz)), 0) AS cumulato_chiuso,
                           coalesce(sum(i.ingressi) FILTER (WHERE i.inizio > CAST(:q AS timestamptz) - interval '1 hour'
                                                              AND i.inizio <= CAST(:q AS timestamptz)), 0) AS ultima_ora,
                           coalesce(sum(i.ingressi) FILTER (WHERE i.inizio = CAST(:q AS timestamptz)), 0) AS ultimo_quarto
                    FROM mart.ingressi_quarto_ora i
                    WHERE i.edizione = :e AND i.data = :d
                    GROUP BY i.padiglione, i.varco
                ),
                prima AS (
                    SELECT sum(p.ingressi) AS cumulato
                    FROM mart.ingressi_quarto_ora p
                    WHERE p.edizione = CAST(:e AS int) - 1 AND p.data = CAST(:dp AS date)
                      AND p.inizio <= CAST(:qp AS timestamptz)
                )
                SELECT o.padiglione, n.nome, o.varco,
                       o.ultima_ora::int AS ultima_ora,
                       o.ultimo_quarto::int AS ultimo_quarto,
                       (sum(o.ingressi_oggi) OVER (PARTITION BY o.padiglione))::int AS ingressi_padiglione,
                       (sum(o.ingressi_oggi) OVER ())::int AS ingressi_totali,
                       (sum(o.ultimo_quarto) OVER ())::int AS ultimo_quarto_totale,
                       round(100.0 * (sum(o.cumulato_chiuso) OVER () - prima.cumulato) / nullif(prima.cumulato, 0), 1)
                           AS confronto_pct,
                       u.ultimo_passaggio_il
                FROM oggi o
                CROSS JOIN prima
                JOIN mart.padiglione n ON n.codice = o.padiglione
                LEFT JOIN mart.ultimo_passaggio_varco u ON u.edizione = :e AND u.data = :d AND u.varco = o.varco
                ORDER BY o.padiglione, o.varco
                """)
                .param("e", edition).param("d", date).param("rif", reference).param("q", lastClosed)
                .param("dp", lastYearDate).param("qp", lastYearClosed)
                .query((rs, n) -> new GateRow(
                        rs.getString("padiglione"),
                        rs.getString("nome"),
                        rs.getString("varco"),
                        rs.getInt("ultima_ora"),
                        rs.getInt("ultimo_quarto"),
                        rs.getInt("ingressi_padiglione"),
                        rs.getInt("ingressi_totali"),
                        rs.getInt("ultimo_quarto_totale"),
                        rs.getBigDecimal("confronto_pct"),
                        lastClosed != null,
                        rs.getObject("ultimo_passaggio_il", OffsetDateTime.class)))
                .list();
    }

    /** Tentativi non validi di un'ora (mart.tentativi_non_validi, granularità oraria: D-API-8). */
    public Attempts attempts(int edition, LocalDate date, int hour) {
        return jdbc.sql("""
                SELECT coalesce(sum(tentativi) FILTER (WHERE tipo = 'antipassback'), 0)::int       AS antipassback,
                       coalesce(sum(tentativi) FILTER (WHERE tipo = 'codice_sconosciuto'), 0)::int AS codice_sconosciuto,
                       coalesce(sum(tentativi) FILTER (WHERE tipo = 'respinto'), 0)::int           AS respinto
                FROM mart.tentativi_non_validi
                WHERE edizione = :e AND data = :d AND ora = :h
                """)
                .param("e", edition).param("d", date).param("h", hour)
                .query((rs, n) -> new Attempts(rs.getInt("antipassback"), rs.getInt("codice_sconosciuto"), rs.getInt("respinto")))
                .single();
    }

    /** Le ore di apertura del giorno, come nella vista a quarti d'ora (dall'apertura all'ultima ora prima della chiusura). */
    public List<Integer> openingHours(int edition, LocalDate date) {
        return jdbc.sql("""
                SELECT DISTINCT extract(hour FROM ora_locale)::int AS ora
                FROM mart.ingressi_quarto_ora
                WHERE edizione = :e AND data = :d
                ORDER BY ora
                """)
                .param("e", edition).param("d", date)
                .query(Integer.class).list();
    }

    /** Ingressi validi per ora (mart.ingressi_orari), sommati su tutti i varchi. Le ore senza ingressi mancano. */
    public Map<Integer, Integer> hourlyEntries(int edition, LocalDate date) {
        Map<Integer, Integer> byHour = new HashMap<>();
        jdbc.sql("""
                SELECT ora, sum(ingressi)::int AS ingressi
                FROM mart.ingressi_orari
                WHERE edizione = :e AND data = :d
                GROUP BY ora
                """)
                .param("e", edition).param("d", date)
                .query((rs, n) -> byHour.put(rs.getInt("ora"), rs.getInt("ingressi")))
                .list();
        return byHour;
    }

    /** Stand con più visite in un'ora (mart.visite_stand_oraria è per ora intera). Visite NULL = dato mancante, escluse. */
    public List<TopStands.Stand> topStands(int edition, LocalDate date, int hour, int limit) {
        return jdbc.sql("""
                SELECT codice_stand, padiglione, sum(visite)::int AS visite
                FROM mart.visite_stand_oraria
                WHERE edizione = :e AND data = :d AND ora = :h AND visite IS NOT NULL
                GROUP BY codice_stand, padiglione
                ORDER BY visite DESC, codice_stand
                LIMIT :limite
                """)
                .param("e", edition).param("d", date).param("h", hour).param("limite", limit)
                .query((rs, n) -> new TopStands.Stand(rs.getString("codice_stand"), rs.getString("padiglione"), rs.getInt("visite")))
                .list();
    }
}
