package it.arcade.access;

import java.util.function.Function;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import it.arcade.security.CurrentUser;

/**
 * La seconda barriera dell'area espositori (POR-08, D8): tutte le letture del portale passano da qui.
 *
 * <p>Dentro {@link #read} la transazione:
 * <ol>
 *   <li>è in sola lettura;</li>
 *   <li>passa al ruolo {@code arcade_portale} (SET LOCAL ROLE), che non legge né mart né core;</li>
 *   <li>ha l'espositore del token in {@code arcade.espositore}, letto dalle funzioni {@code portale.*}
 *       (db/permissions/R__92_portale.sql), che restituiscono solo le sue righe.</li>
 * </ol>
 * Se un endpoint dimentica il filtro e interroga una vista mart, il database risponde "permission denied"
 * invece di restituire i dati degli altri espositori. Ruolo ed espositore valgono solo per quella transazione:
 * la connessione torna al pool con i permessi normali.
 *
 * <p>Esempio, in un controller del portale:
 * <pre>{@code
 * List<Visita> visite = scope.read(db -> db.sql("SELECT * FROM portale.visite_stand_oraria() WHERE edizione = :e")
 *         .param("e", 2026).query(Visita.class).list());
 * }</pre>
 */
@Component
public class ExhibitorScope {

    private final JdbcClient jdbc;
    private final TransactionTemplate readOnly;
    private final TransactionTemplate readWrite;
    private final CurrentUser currentUser;

    public ExhibitorScope(JdbcClient jdbc, PlatformTransactionManager transactions, CurrentUser currentUser) {
        this.jdbc = jdbc;
        this.readOnly = new TransactionTemplate(transactions);
        this.readOnly.setReadOnly(true);
        this.readWrite = new TransactionTemplate(transactions);
        this.currentUser = currentUser;
    }

    /** Letture per l'espositore collegato: il codice viene dal token (CurrentUser), mai dalla richiesta. */
    public <T> T read(Function<JdbcClient, T> work) {
        return readFor(currentUser.exhibitorCode(), work);
    }

    /**
     * Come {@link #read}, con il codice espositore passato esplicitamente. Va usato solo con un codice preso dal
     * token (o nei test): mai con un valore arrivato dal browser.
     */
    public <T> T readFor(String exhibitorCode, Function<JdbcClient, T> work) {
        return inScope(readOnly, exhibitorCode, work);
    }

    /**
     * Come {@link #read}, ma la transazione può scrivere. Serve solo alle funzioni portale.* che registrano
     * qualcosa, come portale.esporta_contatti() con il registro delle esportazioni (POR-09). Il ruolo resta
     * arcade_portale: non può scrivere da nessun'altra parte.
     */
    public <T> T write(Function<JdbcClient, T> work) {
        return writeFor(currentUser.exhibitorCode(), work);
    }

    /** Come {@link #write}, con il codice espositore passato esplicitamente (solo dal token, o nei test). */
    public <T> T writeFor(String exhibitorCode, Function<JdbcClient, T> work) {
        return inScope(readWrite, exhibitorCode, work);
    }

    private <T> T inScope(TransactionTemplate transaction, String exhibitorCode, Function<JdbcClient, T> work) {
        if (!StringUtils.hasText(exhibitorCode)) {
            throw new IllegalArgumentException("Serve il codice dell'espositore");
        }
        return transaction.execute(status -> {
            jdbc.sql("SET LOCAL ROLE arcade_portale").update();
            jdbc.sql("SELECT set_config('arcade.espositore', :codice, true)")
                    .param("codice", exhibitorCode)
                    .query(String.class).single();
            return work.apply(jdbc);
        });
    }
}
