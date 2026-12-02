package io.github.student.agile.resource.dto;

import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

/**
 * Optional date range of the sprint comparison. Both bounds are inclusive UTC calendar days;
 * a missing bound leaves that side of the range open.
 */
public record SprintFilter(LocalDate from, LocalDate to) {

    /** Exactly four-digit year, two-digit month and day; no sign, no extended year. */
    private static final Pattern DATE_FORMAT = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");

    public SprintFilter {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ResponseStatusException(BAD_REQUEST,
                    "'from' (%s) must not be later than 'to' (%s)".formatted(from, to));
        }
    }

    /**
     * Parses request parameters in the YYYY-MM-DD format; null means the parameter is absent.
     * The constructor itself accepts any LocalDate, including MIN and MAX.
     */
    public static SprintFilter of(String from, String to) {
        return new SprintFilter(parse("from", from), parse("to", to));
    }

    public boolean isEmpty() {
        return from == null && to == null;
    }

    private static LocalDate parse(String name, String value) {
        if (value == null) {
            return null;
        }
        // LocalDate.parse also accepts signed and extended years such as -0001-01-01 or +10000-01-01.
        if (!DATE_FORMAT.matcher(value).matches()) {
            throw invalidDate(name, value);
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw invalidDate(name, value);
        }
    }

    private static ResponseStatusException invalidDate(String name, String value) {
        return new ResponseStatusException(BAD_REQUEST,
                "Invalid date '%s': '%s'. Expected format YYYY-MM-DD".formatted(name, value));
    }
}
