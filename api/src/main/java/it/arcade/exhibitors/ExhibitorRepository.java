package it.arcade.exhibitors;

import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * La lettura di core.espositore per GET /espositori/{codice}. Le colonne sono elencate una per una:
 * l'utenza arcade_api può leggere solo queste (db/permissions/R__91_api.sql).
 */
@Repository
public class ExhibitorRepository {

    private final JdbcClient jdbc;

    public ExhibitorRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<ExhibitorView> find(String exhibitorCode) {
        return jdbc.sql("""
                SELECT id, ragione_sociale, partita_iva, settore, citta
                FROM core.espositore
                WHERE id = :id
                """)
                .param("id", exhibitorCode)
                .query((rs, row) -> new ExhibitorView(
                        rs.getString("id"),
                        rs.getString("ragione_sociale"),
                        rs.getString("partita_iva"),
                        rs.getString("settore"),
                        rs.getString("citta")))
                .optional();
    }
}
