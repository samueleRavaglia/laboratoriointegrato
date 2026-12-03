package it.arcade.quality;

import java.sql.Types;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Legge mart.qualita_anomalie (STF-09). Un filtro vuoto non filtra. */
@Repository
public class QualityRepository {

    private final JdbcClient jdbc;

    public QualityRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<DataQuality.Issue> issues(Integer edition, String source) {
        return jdbc.sql("""
                SELECT codice, descrizione, azione, sum(righe)::int AS righe
                FROM mart.qualita_anomalie
                WHERE (CAST(:e AS integer) IS NULL OR edizione = :e)
                  AND (CAST(:s AS text) IS NULL OR sorgente = :s)
                GROUP BY codice, descrizione, azione
                ORDER BY codice, azione
                """)
                .param("e", edition, Types.INTEGER)
                .param("s", source, Types.VARCHAR)
                .query((rs, n) -> new DataQuality.Issue(rs.getString("codice"), rs.getString("descrizione"),
                        rs.getString("azione"), rs.getInt("righe")))
                .list();
    }
}
