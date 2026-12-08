package io.github.student.agile.resource.service.csv;

import java.util.List;
import java.util.stream.Collectors;

public final class CsvWriter {

    public static final char DELIMITER = ',';
    public static final String LINE_SEPARATOR = "\r\n";

    private static final char QUOTE = '"';

    private final StringBuilder content = new StringBuilder();

    public CsvWriter writeRow(List<String> values) {
        content.append(values.stream()
                        .map(CsvWriter::escape)
                        .collect(Collectors.joining(String.valueOf(DELIMITER))))
                .append(LINE_SEPARATOR);
        return this;
    }

    public String build() {
        return content.toString();
    }

    static String escape(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        if (!requiresQuoting(value)) {
            return value;
        }
        String doubledQuotes = value.replace(String.valueOf(QUOTE), "" + QUOTE + QUOTE);
        return QUOTE + doubledQuotes + QUOTE;
    }

    private static boolean requiresQuoting(String value) {
        return value.indexOf(DELIMITER) >= 0
                || value.indexOf(QUOTE) >= 0
                || value.indexOf('\n') >= 0
                || value.indexOf('\r') >= 0;
    }
}