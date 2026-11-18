package it.arcade.contracts;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Le query di POST /contratti su core.contratto, core.riga_contratto, core.espositore, core.stand
 * e core.edizione. SQL scritto a mano con parametri con nome (:codice): niente concatenazione
 * di stringhe, quindi niente SQL injection.
 *
 * <p>L'utenza arcade_api può leggere e inserire solo queste tabelle (db/permissions/R__91_api.sql)
 * e di core.espositore non vede referente ed email: per questo le query elencano sempre le colonne.
 */
@Repository
public class ContractRepository {

    /** Valore di core.contratto.origine per i contratti arrivati dalla Power Platform. */
    static final String ORIGIN_POWER_APPS = "power_apps";

    private final JdbcClient jdbc;

    public ContractRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Mette in fila, fino alla fine della transazione, gli invii con lo stesso codice contratto.
     * Power Automate può mandare lo stesso contratto più volte nello stesso istante: senza questo blocco
     * due invii potrebbero controllare il database a metà dell'altro e rispondere 409 a un nuovo tentativo.
     */
    public void lockContractCode(String contractCode) {
        jdbc.sql("SELECT count(*) FROM (SELECT pg_advisory_xact_lock(hashtext('contratto:' || :codice))) bloccato")
                .param("codice", contractCode)
                .query(Long.class).single();
    }

    public boolean editionExists(int edition) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM core.edizione WHERE anno = :anno)")
                .param("anno", edition)
                .query(Boolean.class).single();
    }

    public boolean standExists(String standCode) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM core.stand WHERE codice = :codice)")
                .param("codice", standCode)
                .query(Boolean.class).single();
    }

    /** La ragione sociale di un espositore già in archivio; vuoto se l'espositore è nuovo. */
    public Optional<String> exhibitorName(String exhibitorCode) {
        return jdbc.sql("SELECT ragione_sociale FROM core.espositore WHERE id = :id")
                .param("id", exhibitorCode)
                .query(String.class).optional();
    }

    /** Il codice del contratto che occupa già lo stand in quell'edizione, se c'è. */
    public Optional<String> contractForStand(int edition, String standCode) {
        return jdbc.sql("SELECT id FROM core.contratto WHERE edizione = :edizione AND codice_stand = :stand")
                .param("edizione", edition)
                .param("stand", standCode)
                .query(String.class).optional();
    }

    /** Un espositore nuovo: solo l'anagrafica dell'azienda, il referente resta nel back-office. */
    public void insertExhibitor(ContractRequest.Exhibitor exhibitor) {
        jdbc.sql("""
                INSERT INTO core.espositore (id, ragione_sociale, partita_iva, settore, citta)
                VALUES (:id, :ragione_sociale, :partita_iva, :settore, :citta)
                """)
                .param("id", exhibitor.code())
                .param("ragione_sociale", exhibitor.companyName())
                .param("partita_iva", exhibitor.vatNumber())
                .param("settore", exhibitor.sector())
                .param("citta", exhibitor.city())
                .update();
    }

    /** Il contratto e le sue righe. Va chiamato dentro una transazione (ContractService). */
    public void insert(ContractRequest contract) {
        jdbc.sql("""
                INSERT INTO core.contratto (id, edizione, id_espositore, codice_stand, data_firma,
                                            imponibile_listino_eur, sconto_pct, imponibile_eur, rinnovo, origine)
                VALUES (:id, :edizione, :espositore, :stand, :data_firma,
                        :listino, :sconto, :imponibile, :rinnovo, :origine)
                """)
                .param("id", contract.code())
                .param("edizione", contract.edition())
                .param("espositore", contract.exhibitor().code())
                .param("stand", contract.standCode())
                .param("data_firma", contract.signedOn())
                .param("listino", contract.listPrice())
                .param("sconto", contract.discount())
                .param("imponibile", contract.netPrice())
                .param("rinnovo", contract.renewal())
                .param("origine", ORIGIN_POWER_APPS)
                .update();

        for (ContractRequest.Line line : contract.lines()) {
            jdbc.sql("""
                    INSERT INTO core.riga_contratto (id_contratto, riga, codice_voce, descrizione,
                                                     quantita, prezzo_unitario_eur, importo_eur)
                    VALUES (:contratto, :riga, :voce, :descrizione, :quantita, :prezzo, :importo)
                    """)
                    .param("contratto", contract.code())
                    .param("riga", line.number())
                    .param("voce", line.itemCode())
                    .param("descrizione", line.description())
                    .param("quantita", line.quantity())
                    .param("prezzo", line.unitPrice())
                    .param("importo", line.amount())
                    .update();
        }
    }

    /**
     * Il contratto salvato, con le righe in ordine e la ragione sociale dell'espositore.
     *
     * <p>Prima la testata, poi le righe. L'ordine conta: ogni query vede i dati confermati in quell'istante,
     * e un altro invio dello stesso contratto può confermare la sua transazione tra le due query.
     * Testata e righe si confermano insieme, quindi se la testata c'è ci sono anche le righe;
     * al contrario si rischierebbe di vedere la testata senza righe e rispondere 409 a un nuovo tentativo.
     */
    public Optional<ContractView> find(String contractCode) {
        Optional<ContractView> header = jdbc.sql("""
                SELECT c.id, c.edizione, c.id_espositore, e.ragione_sociale, c.codice_stand, c.data_firma,
                       c.imponibile_listino_eur, c.sconto_pct, c.imponibile_eur, c.rinnovo, c.origine
                FROM core.contratto c
                JOIN core.espositore e ON e.id = c.id_espositore
                WHERE c.id = :id
                """)
                .param("id", contractCode)
                .query((rs, row) -> contract(rs, List.of()))
                .optional();
        if (header.isEmpty()) {
            return header;
        }

        List<ContractView.Line> lines = jdbc.sql("""
                SELECT riga, codice_voce, descrizione, quantita, prezzo_unitario_eur, importo_eur
                FROM core.riga_contratto
                WHERE id_contratto = :id
                ORDER BY riga
                """)
                .param("id", contractCode)
                .query(ContractRepository::line)
                .list();
        ContractView c = header.get();
        return Optional.of(new ContractView(c.code(), c.edition(), c.exhibitor(), c.standCode(), c.signedOn(),
                c.listPrice(), c.discount(), c.netPrice(), c.renewal(), lines, c.origin()));
    }

    private static ContractView contract(ResultSet rs, List<ContractView.Line> lines) throws SQLException {
        return new ContractView(
                rs.getString("id"),
                rs.getInt("edizione"),
                new ContractView.Exhibitor(rs.getString("id_espositore"), rs.getString("ragione_sociale")),
                rs.getString("codice_stand"),
                rs.getObject("data_firma", LocalDate.class),
                rs.getBigDecimal("imponibile_listino_eur"),
                rs.getBigDecimal("sconto_pct"),
                rs.getBigDecimal("imponibile_eur"),
                rs.getBoolean("rinnovo"),
                lines,
                rs.getString("origine"));
    }

    private static ContractView.Line line(ResultSet rs, int row) throws SQLException {
        return new ContractView.Line(
                rs.getInt("riga"),
                rs.getString("codice_voce"),
                rs.getString("descrizione"),
                rs.getBigDecimal("quantita"),
                rs.getBigDecimal("prezzo_unitario_eur"),
                rs.getBigDecimal("importo_eur"));
    }
}
