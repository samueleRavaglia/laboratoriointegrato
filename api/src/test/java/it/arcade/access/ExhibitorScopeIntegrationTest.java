package it.arcade.access;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;

import it.arcade.integration.DatabaseTest;

/**
 * POR-08: "l'espositore A chiede i dati di B e non riceve nulla", su un PostgreSQL vero con l'utenza arcade_api.
 * ESP961 (A) e ESP962 (B) hanno uno stand ciascuno in P1 con visite il 18/12/2026.
 */
@SpringBootTest
class ExhibitorScopeIntegrationTest extends DatabaseTest {

    private static final String A = "ESP961";
    private static final String B = "ESP962";

    @Autowired
    private ExhibitorScope scope;

    @Autowired
    private JdbcClient jdbc;

    @BeforeAll
    static void seed() {
        asOwner("""
                INSERT INTO core.espositore (id, ragione_sociale) VALUES ('ESP961', 'Alfa S.r.l.'), ('ESP962', 'Beta S.r.l.');
                INSERT INTO core.stand (codice, padiglione, mq, posizione, attivo_dal)
                VALUES ('P1-H01', 'P1', 16, 'linea', 2026), ('P1-H02', 'P1', 16, 'linea', 2026);
                INSERT INTO core.contratto (id, edizione, id_espositore, codice_stand, data_firma, imponibile_listino_eur,
                                            sconto_pct, imponibile_eur, rinnovo, origine)
                VALUES ('C2026-0601', 2026, 'ESP961', 'P1-H01', '2026-06-01', 3000, 0, 3000, false, 'power_apps'),
                       ('C2026-0602', 2026, 'ESP962', 'P1-H02', '2026-06-01', 3000, 0, 3000, false, 'power_apps');
                INSERT INTO core.visita_stand_oraria (codice_stand, edizione, ora_inizio, scansioni, sorgente)
                VALUES ('P1-H01', 2026, '2026-12-18 10:00+01', 11, 'test'), ('P1-H02', 2026, '2026-12-18 10:00+01', 22, 'test');
                """);
    }

    @Test
    void anExhibitorSeesOnlyItsOwnRows() {
        List<String> exhibitors = scope.readFor(A, db -> db.sql(
                "SELECT DISTINCT id_espositore FROM portale.visite_stand_oraria()").query(String.class).list());
        assertThat(exhibitors).containsExactly(A);

        Integer visits = scope.readFor(A, db -> db.sql("""
                SELECT visite FROM portale.visite_stand_oraria()
                WHERE codice_stand = 'P1-H01' AND data = '2026-12-18' AND ora = 10
                """).query(Integer.class).single());
        assertThat(visits).isEqualTo(11);
    }

    @Test
    void askingForAnotherExhibitorReturnsNothing() {
        List<String> rows = scope.readFor(A, db -> db.sql(
                "SELECT codice_stand FROM portale.visite_stand_oraria() WHERE id_espositore = :altro OR codice_stand = 'P1-H02'")
                .param("altro", B).query(String.class).list());
        assertThat(rows).isEmpty();

        List<String> asB = scope.readFor(B, db -> db.sql(
                "SELECT DISTINCT codice_stand FROM portale.contatti_stand()").query(String.class).list());
        assertThat(asB).containsExactly("P1-H02");
    }

    @Test
    void aForgottenFilterOnMartIsRefusedByTheDatabase() {
        // Un endpoint scritto male che legge la vista mart senza filtro: dentro lo scope fallisce, non restituisce B.
        assertThatThrownBy(() -> scope.readFor(A, db -> db.sql(
                "SELECT count(*) FROM mart.visite_stand_oraria").query(Long.class).single()))
                .isInstanceOf(DataAccessException.class)
                .rootCause()   // il messaggio di PostgreSQL sta nella causa originale
                .hasMessageContaining("permission denied for schema mart");
    }

    @Test
    void thePortalCannotWrite() {
        assertThatThrownBy(() -> scope.readFor(A, db -> db.sql(
                "SELECT core.imposta_password_espositore('ESP961', 'una-password-lunga')").query(String.class).single()))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void afterTheScopeTheConnectionHasItsNormalPermissionsAgain() {
        scope.readFor(A, db -> db.sql("SELECT count(*) FROM portale.contatti_stand()").query(Long.class).single());
        // Fuori dallo scope l'utenza arcade_api legge di nuovo mart (come serve agli altri endpoint) e non ha espositore.
        assertThat(jdbc.sql("SELECT count(*) FROM mart.visite_stand_oraria WHERE id_espositore IN ('ESP961', 'ESP962')")
                .query(Long.class).single()).isPositive();
        assertThat(jdbc.sql("SELECT current_user").query(String.class).single()).isEqualTo("arcade_api");
        assertThat(jdbc.sql("SELECT coalesce(current_setting('arcade.espositore', true), '')")
                .query(String.class).single()).isEmpty();
    }

    @Test
    void withoutATokenThereIsNoScope() {
        assertThatThrownBy(() -> scope.read(db -> 1)).isInstanceOf(AuthenticationCredentialsNotFoundException.class);
    }
}
