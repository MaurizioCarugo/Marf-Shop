package it.maurizioc.marf.controller;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

final class CsvWriter {

    private static final char SEPARATOR = ';';

    private CsvWriter() {
    }

    static byte[] toUtf8(List<String> headers, List<Object[]> rows) {
        StringBuilder csv = new StringBuilder("\uFEFF");
        appendRow(csv, headers.toArray());
        for (Object[] row : rows) {
            appendRow(csv, row);
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void appendRow(StringBuilder csv, Object[] cells) {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) {
                csv.append(SEPARATOR);
            }
            appendCell(csv, cells[i]);
        }
        csv.append("\r\n");
    }

    private static void appendCell(StringBuilder csv, Object value) {
        String text = format(value);
        if (value instanceof String && isSpreadsheetFormula(text)) {
            text = "'" + text;
        }

        boolean quote = text.indexOf(SEPARATOR) >= 0
                || text.indexOf('"') >= 0
                || text.indexOf('\r') >= 0
                || text.indexOf('\n') >= 0;
        if (quote) {
            csv.append('"');
            for (int i = 0; i < text.length(); i++) {
                char character = text.charAt(i);
                if (character == '"') {
                    csv.append('"');
                }
                csv.append(character);
            }
            csv.append('"');
        } else {
            csv.append(text);
        }
    }

    private static String format(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof BigDecimal decimal) {
            return decimal.toPlainString();
        }
        return value.toString();
    }

    private static boolean isSpreadsheetFormula(String value) {
        int firstMeaningfulCharacter = 0;
        while (firstMeaningfulCharacter < value.length()
                && Character.isWhitespace(value.charAt(firstMeaningfulCharacter))) {
            firstMeaningfulCharacter++;
        }
        if (firstMeaningfulCharacter == value.length()) {
            return false;
        }
        char first = value.charAt(firstMeaningfulCharacter);
        return first == '=' || first == '+' || first == '-' || first == '@';
    }
}
