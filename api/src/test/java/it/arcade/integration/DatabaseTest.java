package it.arcade.integration;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

import org.flywaydb.core.Flyway;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Base dei test d'integrazione: un PostgreSQL 16.4 vero (la stessa immagine di docker-compose.yml)
 * avviato in Docker da Testcontainers, una volta sola per tutti i test.
 *
 * <p>Lo schema si costruisce come in produzione: Flyway applica db/migrations, db/views e
 * db/permissions. Poi si crea l'utenza arcade_api con gli stessi ruoli di scripts/sql/crea-utenti.sql,
 * e l'API si collega con quella: se a R__91_api.sql manca un permesso, i test falliscono.
 *
 * <p>Serve Docker acceso. I dati di prova li inserisce ogni test, con codici diversi tra un test e l'altro.
 */
@ActiveProfiles("test")
public abstract class DatabaseTest {

    static final String API_USER = "arcade_api";
    static final String API_PASSWORD = "password-dei-test";

    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16.4")
            .withDatabaseName("arcade")
            .withUsername("arcade")
            .withPassword("arcade_test");

    static {
        POSTGRES.start();
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("filesystem:../db/migrations", "filesystem:../db/views", "filesystem:../db/permissions")
                .load()
                .migrate();
        asOwner("""
                CREATE ROLE arcade_api LOGIN PASSWORD '%s';
                GRANT arcade_mart_lettura, arcade_api_scrittura, arcade_portale TO arcade_api;
                """.formatted(API_PASSWORD));
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", () -> API_USER);
        registry.add("spring.datasource.password", () -> API_PASSWORD);
    }

    /** Il primo valore della prima riga, letto come proprietario: serve ai test per controllare cosa c'è in core. */
    protected static String scalar(String sql) {
        try (Connection connection = DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             Statement statement = connection.createStatement();
             var rs = statement.executeQuery(sql)) {
            return rs.next() ? rs.getString(1) : null;
        } catch (SQLException e) {
            throw new IllegalStateException("Query di controllo fallita: " + e.getMessage(), e);
        }
    }

    /** SQL eseguito come proprietario del database (arcade), per preparare i dati di prova. */
    protected static void asOwner(String sql) {
        try (Connection connection = DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             Statement statement = connection.createStatement()) {
            statement.execute(sql);
        } catch (SQLException e) {
            throw new IllegalStateException("SQL di preparazione fallito: " + e.getMessage(), e);
        }
    }
}
