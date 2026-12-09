package io.github.student.agile.export;

import org.springframework.stereotype.Component;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.CSV_ROW_SIZE_MISMATCH;

@Component
public class CsvWriter {

    private static final String DELIMITER = ",";
    private static final String LINE_SEPARATOR = "\r\n";
    private static final String QUOTE = "\"";
    private static final String ESCAPED_QUOTE = QUOTE + QUOTE;
    private static final String EMPTY_CELL = "";
    private static final String FORMULA_NEUTRALIZING_PREFIX = "'";
    private static final Set<Character> FORMULA_PREFIXES = Set.of('=', '+', '-', '@', '\t', '\r');
    private static final Pattern CHARACTERS_REQUIRING_QUOTES = Pattern.compile("[,\"\r\n]");

    public String write(List<String> headers, List<? extends List<?>> rows) {
        requireRowsMatchingHeaders(headers, rows);
        return Stream.<List<?>>concat(Stream.of(headers), rows.stream())
                .map(CsvWriter::toLine)
                .collect(Collectors.joining());
    }

    private static void requireRowsMatchingHeaders(List<String> headers, List<? extends List<?>> rows) {
        if (rows.stream().anyMatch(row -> row.size() != headers.size())) {
            throw new IllegalArgumentException(CSV_ROW_SIZE_MISMATCH);
        }
    }

    private static String toLine(List<?> cells) {
        return cells.stream()
                .map(CsvWriter::toCell)
                .collect(Collectors.joining(DELIMITER, EMPTY_CELL, LINE_SEPARATOR));
    }

    private static String toCell(Object value) {
        return switch (value) {
            case null -> EMPTY_CELL;
            case Number number -> number.toString();
            case ZonedDateTime dateTime -> dateTime.truncatedTo(ChronoUnit.SECONDS).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
            default -> quoteIfNeeded(neutralizeFormula(value.toString()));
        };
    }

    private static String neutralizeFormula(String text) {
        return startsWithFormulaPrefix(text) ? FORMULA_NEUTRALIZING_PREFIX + text : text;
    }

    private static boolean startsWithFormulaPrefix(String text) {
        return !text.isEmpty() && FORMULA_PREFIXES.contains(text.charAt(0));
    }

    private static String quoteIfNeeded(String text) {
        return CHARACTERS_REQUIRING_QUOTES.matcher(text).find()
                ? QUOTE + text.replace(QUOTE, ESCAPED_QUOTE) + QUOTE
                : text;
    }
}
