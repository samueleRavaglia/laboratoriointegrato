package it.arcade.security;

import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Gli account del portale espositori in core.account_espositore (POR-06, db/migrations/V10).
 *
 * <p>L'utenza arcade_api può creare un account (senza password) e leggerlo al login, ma non cambiare
 * password né cancellare account: lo fa solo lo staff con scripts/imposta-password-espositore.sh.
 */
@Repository
public class ExhibitorAccountRepository {

    private final JdbcClient jdbc;

    public ExhibitorAccountRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Crea l'account di un espositore, se non ne ha già uno. Lo chiama POST /contratti nella stessa
     * transazione del contratto: se il contratto non viene scritto, non resta nemmeno l'account.
     */
    public void createIfMissing(String exhibitorCode) {
        jdbc.sql("""
                INSERT INTO core.account_espositore (username, id_espositore, origine)
                VALUES (:codice, :codice, 'contratto')
                ON CONFLICT (id_espositore) DO NOTHING
                """)
                .param("codice", exhibitorCode)
                .update();
    }

    /** L'account attivo e con la password impostata; vuoto se non esiste, è sospeso o è ancora da attivare. */
    public Optional<UserDirectory.RegisteredUser> findUsable(String username) {
        return jdbc.sql("""
                SELECT a.username, a.id_espositore, e.ragione_sociale, a.password_hash
                FROM core.account_espositore a
                JOIN core.espositore e ON e.id = a.id_espositore
                WHERE a.username = :username AND a.attivo AND a.password_hash IS NOT NULL
                """)
                .param("username", username)
                .query((rs, row) -> new UserDirectory.RegisteredUser(
                        rs.getString("username"),
                        Role.ESPOSITORE,
                        new SecurityProperties.Exhibitor(rs.getString("id_espositore"), rs.getString("ragione_sociale")),
                        rs.getString("password_hash")))
                .optional();
    }
}
