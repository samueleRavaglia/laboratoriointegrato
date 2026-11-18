package it.arcade.contacts;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Il file CSV dell'export: BOM, colonne del contratto, virgolette e protezione dalle formule. */
class ContactCsvTest {

    @Test
    void theFileHasTheBomTheHeaderAndOneLinePerContact() {
        byte[] file = ContactCsv.write(List.of(new ContactCsv.Row("visitatore@esempio.invalid", "25-34", "MI",
                "Giochi indie", OffsetDateTime.parse("2026-12-19T11:14:31.123456Z"))));

        assertThat(file[0]).isEqualTo((byte) 0xEF);
        assertThat(file[1]).isEqualTo((byte) 0xBB);
        assertThat(file[2]).isEqualTo((byte) 0xBF);
        String text = new String(file, 3, file.length - 3, StandardCharsets.UTF_8);
        // Come l'esempio del contratto, con l'ora della fiera al secondo
        assertThat(text).isEqualTo("email;fascia_eta;provincia;interesse;raccolto_il\n"
                + "visitatore@esempio.invalid;25-34;MI;Giochi indie;2026-12-19T12:14:31+01:00\n");
    }

    @Test
    void separatorsQuotesAndNewLinesAreQuoted() {
        assertThat(ContactCsv.field("retro; arcade")).isEqualTo("\"retro; arcade\"");
        assertThat(ContactCsv.field("il \"meglio\"")).isEqualTo("\"il \"\"meglio\"\"\"");
        assertThat(ContactCsv.field("due\nrighe")).isEqualTo("\"due\nrighe\"");
        assertThat(ContactCsv.field(null)).isEmpty();
        assertThat(ContactCsv.field("Città")).isEqualTo("Città");
    }

    @Test
    void valuesThatLookLikeFormulasAreNotExecutedByExcel() {
        assertThat(ContactCsv.field("=HYPERLINK(\"http://x\")")).isEqualTo("\"'=HYPERLINK(\"\"http://x\"\")\"");
        assertThat(ContactCsv.field("+39 333")).isEqualTo("'+39 333");
        assertThat(ContactCsv.field("-1")).isEqualTo("'-1");
        assertThat(ContactCsv.field("@somma")).isEqualTo("'@somma");
        assertThat(ContactCsv.field("e-sport")).isEqualTo("e-sport");   // il trattino in mezzo va bene
    }
}
