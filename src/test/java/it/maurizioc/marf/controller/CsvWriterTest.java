package it.maurizioc.marf.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

class CsvWriterTest {

    @Test
    void writesUtf8BomAndEscapesCsvSpecialCharacters() {
        String csv = new String(
                CsvWriter.toUtf8(List.of("Nome", "Email"), List.<Object[]>of(
                        new Object[] { "Doe; \"Jo\"\nSmith", "customer@example.test" })),
                StandardCharsets.UTF_8);

        assertTrue(csv.startsWith("\uFEFF"));
        assertTrue(csv.contains("\"Doe; \"\"Jo\"\"\nSmith\";customer@example.test\r\n"));
    }

    @Test
    void neutralizesSpreadsheetFormulasInTextCells() {
        String csv = new String(
                CsvWriter.toUtf8(List.of("Prodotto"), List.<Object[]>of(
                        new Object[] { "=HYPERLINK(\"https://example.test\")" })),
                StandardCharsets.UTF_8);

        assertEquals("\uFEFFProdotto\r\n\"'=HYPERLINK(\"\"https://example.test\"\")\"\r\n", csv);
    }
}
