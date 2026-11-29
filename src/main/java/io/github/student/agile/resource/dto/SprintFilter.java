package io.github.student.agile.resource.dto;

import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

/**
 * Optional date range of the sprint comparison. Both bounds are inclusive UTC calendar days;
 * a missing bound leaves that side of the range open.
 */
public record SprintFilter(LocalDate from, LocalDate to) {

    public SprintFilter {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ResponseStatusException(BAD_REQUEST,
                    "'from' (%s) must not be later than 'to' (%s)".formatted(from, to));
        }
    }

    /** Parses request parameters in the YYYY-MM-DD format; null means the parameter is absent. */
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
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new ResponseStatusException(BAD_REQUEST,
                    "Invalid date '%s': '%s'. Expected format YYYY-MM-DD".formatted(name, value));
        }
    }
}
