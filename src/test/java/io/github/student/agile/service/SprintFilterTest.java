package io.github.student.agile.service;

import io.github.student.agile.resource.dto.SprintFilter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.http.HttpStatus.BAD_REQUEST;

class SprintFilterTest {

    @Test
    void missingParametersGiveAnEmptyFilter() {
        assertTrue(SprintFilter.of(null, null).isEmpty());
    }

    @Test
    void eachBoundMayBeGivenAlone() {
        SprintFilter onlyFrom = SprintFilter.of("2026-11-01", null);
        SprintFilter onlyTo = SprintFilter.of(null, "2026-11-30");

        assertEquals(new SprintFilter(LocalDate.of(2026, 11, 1), null), onlyFrom);
        assertEquals(new SprintFilter(null, LocalDate.of(2026, 11, 30)), onlyTo);
        assertFalse(onlyFrom.isEmpty());
        assertFalse(onlyTo.isEmpty());
    }

    @Test
    void sameDayIsAValidOneDayRange() {
        assertEquals(new SprintFilter(LocalDate.of(2026, 11, 15), LocalDate.of(2026, 11, 15)),
                SprintFilter.of("2026-11-15", "2026-11-15"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "2026-13-01", "2026-02-30", "2026-11-1", "01.11.2026", "2026-11-01T00:00:00Z", "", " ",
            // LocalDate.parse accepts signed and extended years; the API accepts only YYYY-MM-DD.
            "-0001-01-01", "+10000-01-01", "+2026-11-01", "10000-01-01", "-2026-11-01", " 2026-11-01", "2026-11-01 "})
    void invalidFromReturnsBadRequestNamingTheParameter(String value) {
        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> SprintFilter.of(value, null));

        assertEquals(BAD_REQUEST, error.getStatusCode());
        assertEquals("Invalid date 'from': '" + value + "'. Expected format YYYY-MM-DD", error.getReason());
    }

    @Test
    void invalidToReturnsBadRequestNamingTheParameter() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> SprintFilter.of("2026-11-01", "tomorrow"));

        assertEquals(BAD_REQUEST, error.getStatusCode());
        assertEquals("Invalid date 'to': 'tomorrow'. Expected format YYYY-MM-DD", error.getReason());
    }

    @ParameterizedTest
    @ValueSource(strings = {"-0001-01-01", "+10000-01-01"})
    void signedOrExtendedYearInToReturnsBadRequest(String value) {
        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> SprintFilter.of(null, value));

        assertEquals(BAD_REQUEST, error.getStatusCode());
        assertEquals("Invalid date 'to': '" + value + "'. Expected format YYYY-MM-DD", error.getReason());
    }

    @Test
    void constructorStillAcceptsExtremeDates() {
        SprintFilter filter = new SprintFilter(LocalDate.MIN, LocalDate.MAX);

        assertEquals(LocalDate.MIN, filter.from());
        assertEquals(LocalDate.MAX, filter.to());
    }

    @Test
    void fromLaterThanToReturnsBadRequest() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> SprintFilter.of("2026-12-01", "2026-11-01"));

        assertEquals(BAD_REQUEST, error.getStatusCode());
        assertEquals("'from' (2026-12-01) must not be later than 'to' (2026-11-01)", error.getReason());
    }
}
