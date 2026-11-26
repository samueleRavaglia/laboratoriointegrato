package it.arcade.contacts;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Il file CSV dell'export dei contatti, con le colonne del contratto (email;fascia_eta;provincia;interesse;raccolto_il).
 *
 * <ul>
 *   <li>UTF-8 con BOM: senza, Excel in italiano mostra male le lettere accentate;</li>
 *   <li>separatore ";" (Excel italiano) e virgolette solo dove servono (";", virgolette, a capo);</li>
 *   <li>protezione dalle formule: un valore che inizia con = + - @ (per esempio un "interesse" scritto apposta come
 *       =HYPERLINK(...)) viene preceduto da un apostrofo, così Excel lo mostra come testo e non lo esegue.</li>
 * </ul>
 */
public final class ContactCsv {

    /** Una riga dell'export, come la restituisce portale.esporta_contatti(). */
    public record Row(String email, String ageBand, String province, String interest, OffsetDateTime collectedAt) {
    }

    static final String HEADER = "email;fascia_eta;provincia;interesse;raccolto_il";
    private static final byte[] BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
    private static final ZoneId FAIR_ZONE = ZoneId.of("Europe/Rome");

    private ContactCsv() {
    }

    public static byte[] write(List<Row> rows) {
        StringBuilder csv = new StringBuilder(HEADER).append('\n');
        for (Row row : rows) {
            csv.append(field(row.email())).append(';')
                    .append(field(row.ageBand())).append(';')
                    .append(field(row.province())).append(';')
                    .append(field(row.interest())).append(';')
                    .append(field(time(row.collectedAt()))).append('\n');
        }
        byte[] text = csv.toString().getBytes(StandardCharsets.UTF_8);
        byte[] file = new byte[BOM.length + text.length];
        System.arraycopy(BOM, 0, file, 0, BOM.length);
        System.arraycopy(text, 0, file, BOM.length, text.length);
        return file;
    }

    /** Come nell'esempio del contratto: 2026-12-19T12:14:31+01:00, ora della fiera, al secondo. */
    private static String time(OffsetDateTime value) {
        if (value == null) {
            return "";
        }
        return value.atZoneSameInstant(FAIR_ZONE).toOffsetDateTime().truncatedTo(ChronoUnit.SECONDS)
                .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    static String field(String value) {
        if (value == null) {
            return "";
        }
        String safe = startsLikeAFormula(value) ? "'" + value : value;
        if (safe.contains(";") || safe.contains("\"") || safe.contains("\n") || safe.contains("\r")) {
            return '"' + safe.replace("\"", "\"\"") + '"';
        }
        return safe;
    }

    private static boolean startsLikeAFormula(String value) {
        return !value.isEmpty() && "=+-@\t\r".indexOf(value.charAt(0)) >= 0;
    }
}
