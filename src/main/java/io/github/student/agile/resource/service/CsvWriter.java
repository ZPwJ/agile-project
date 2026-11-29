package io.github.student.agile.resource.service;

import java.util.Arrays;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Minimal RFC 4180 writer: fields separated by commas, every record ended with CRLF.
 */
public final class CsvWriter {

    private static final String SEPARATOR = ",";
    private static final String LINE_END = "\r\n";

    private CsvWriter() {
    }

    /**
     * A field containing a comma, a double quote, CR or LF is enclosed in double quotes,
     * and each double quote inside it is doubled. A null value gives an empty field.
     */
    public static String escape(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(SEPARATOR) || value.contains("\"") || value.contains("\r") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    /** One record: escaped values (null as an empty field) joined by commas and ended with CRLF. */
    public static String row(Object... values) {
        return Arrays.stream(values)
                .map(value -> escape(Objects.toString(value, null)))
                .collect(Collectors.joining(SEPARATOR, "", LINE_END));
    }
}
