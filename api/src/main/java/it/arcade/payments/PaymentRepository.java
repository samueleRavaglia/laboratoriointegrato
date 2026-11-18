package it.arcade.payments;

import java.time.LocalDate;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Le query di POST /pagamenti su core.pagamento. L'utenza arcade_api può inserire e aggiornare solo
 * scadenza, data di pagamento e importo (db/permissions/R__91_api.sql): niente DELETE.
 */
@Repository
public class PaymentRepository {

    private final JdbcClient jdbc;

    public PaymentRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Mette in fila, fino alla fine della transazione, gli invii dello stesso pagamento (contratto + tipo). */
    public void lock(String contractCode, String type) {
        jdbc.sql("SELECT count(*) FROM (SELECT pg_advisory_xact_lock(hashtext('pagamento:' || :codice || ':' || :tipo))) b")
                .param("codice", contractCode)
                .param("tipo", type)
                .query(Long.class).single();
    }

    /** L'origine del contratto (storico o power_apps); vuoto se il contratto non esiste. */
    public Optional<String> contractOrigin(String contractCode) {
        return jdbc.sql("SELECT origine FROM core.contratto WHERE id = :codice")
                .param("codice", contractCode)
                .query(String.class).optional();
    }

    public Optional<PaymentView> find(String contractCode, String type) {
        return jdbc.sql("""
                SELECT id_contratto, tipo, scadenza, pagato_il, importo_eur
                FROM core.pagamento
                WHERE id_contratto = :codice AND tipo = :tipo
                """)
                .param("codice", contractCode)
                .param("tipo", type)
                .query((rs, row) -> new PaymentView(
                        rs.getString("id_contratto"),
                        rs.getString("tipo"),
                        rs.getObject("scadenza", LocalDate.class),
                        rs.getObject("pagato_il", LocalDate.class),
                        rs.getBigDecimal("importo_eur")))
                .optional();
    }

    public void insert(PaymentRequest payment) {
        jdbc.sql("""
                INSERT INTO core.pagamento (id_contratto, tipo, scadenza, pagato_il, importo_eur)
                VALUES (:codice, :tipo, :scadenza, :pagato_il, :importo)
                """)
                .param("codice", payment.contractCode())
                .param("tipo", payment.type())
                .param("scadenza", payment.dueOn())
                .param("pagato_il", payment.paidOn())
                .param("importo", payment.amount())
                .update();
    }

    public void update(PaymentRequest payment) {
        jdbc.sql("""
                UPDATE core.pagamento
                SET scadenza = :scadenza, pagato_il = :pagato_il, importo_eur = :importo
                WHERE id_contratto = :codice AND tipo = :tipo
                """)
                .param("codice", payment.contractCode())
                .param("tipo", payment.type())
                .param("scadenza", payment.dueOn())
                .param("pagato_il", payment.paidOn())
                .param("importo", payment.amount())
                .update();
    }
}
