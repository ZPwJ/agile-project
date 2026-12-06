package io.github.student.agile.analytics;

import io.github.student.agile.exception.definition.InvalidRequestException;
import io.github.student.agile.resource.analytics.SprintDateRange;
import io.github.student.agile.resource.domain.Sprint;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZonedDateTime;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DATE_RANGE_INVALID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests of the date filter rule (WF-6), without Spring.
 * Range used by most tests: 2026-11-10 – 2026-11-20, both inclusive.
 */
class SprintDateRangeTest {

    private static final LocalDate FROM = LocalDate.parse("2026-11-10");
    private static final LocalDate TO = LocalDate.parse("2026-11-20");
    private static final SprintDateRange RANGE = SprintDateRange.of(FROM, TO);

    // --- bounds of a range with from and to ---

    @Test
    void sprintStartingExactlyOnTo_isIncluded() {
        assertThat(RANGE.includes(at("2026-11-20T23:59:59Z"), at("2026-11-30T10:00:00Z"))).isTrue();
    }

    @Test
    void sprintEndingExactlyOnFrom_isIncluded() {
        assertThat(RANGE.includes(at("2026-11-01T09:00:00Z"), at("2026-11-10T00:00:00Z"))).isTrue();
    }

    @Test
    void sprintEndingTheDayBeforeFrom_isExcluded() {
        assertThat(RANGE.includes(at("2026-11-01T09:00:00Z"), at("2026-11-09T23:59:59Z"))).isFalse();
    }

    @Test
    void sprintStartingTheDayAfterTo_isExcluded() {
        assertThat(RANGE.includes(at("2026-11-21T00:00:00Z"), at("2026-11-30T10:00:00Z"))).isFalse();
    }

    @Test
    void sprintCoveringTheWholeRange_isIncluded() {
        assertThat(RANGE.includes(at("2026-11-01T09:00:00Z"), at("2026-11-30T17:00:00Z"))).isTrue();
    }

    @Test
    void sprintInsideTheRange_isIncluded() {
        assertThat(RANGE.includes(at("2026-11-12T09:00:00Z"), at("2026-11-18T17:00:00Z"))).isTrue();
    }

    // --- ongoing and not started sprints ---

    @Test
    void ongoingSprintStartedBeforeTo_isIncluded() {
        assertThat(RANGE.includes(at("2026-11-01T09:00:00Z"), null)).isTrue();
    }

    @Test
    void ongoingSprintStartedAfterTo_isExcluded() {
        assertThat(RANGE.includes(at("2026-11-21T09:00:00Z"), null)).isFalse();
    }

    @Test
    void notStartedSprint_isExcluded_whenOnlyFromIsGiven() {
        assertThat(SprintDateRange.of(FROM, null).includes(null, null)).isFalse();
    }

    @Test
    void notStartedSprint_isExcluded_whenOnlyToIsGiven() {
        assertThat(SprintDateRange.of(null, TO).includes(null, null)).isFalse();
    }

    @Test
    void notStartedSprint_isExcluded_whenFromAndToAreGiven() {
        assertThat(RANGE.includes(null, null)).isFalse();
    }

    // --- only from, only to, no bounds ---

    @Test
    void onlyFrom_includesSprintStartedLongBeforeButEndingOnOrAfterFrom() {
        SprintDateRange onlyFrom = SprintDateRange.of(FROM, null);

        assertThat(onlyFrom.includes(at("2025-01-01T09:00:00Z"), at("2026-11-10T08:00:00Z"))).isTrue();
        assertThat(onlyFrom.includes(at("2030-01-01T09:00:00Z"), null)).isTrue();
    }

    @Test
    void onlyFrom_excludesSprintEndedBeforeFrom() {
        SprintDateRange onlyFrom = SprintDateRange.of(FROM, null);

        assertThat(onlyFrom.includes(at("2026-11-01T09:00:00Z"), at("2026-11-09T17:00:00Z"))).isFalse();
    }

    @Test
    void onlyTo_includesSprintStartedOnOrBeforeTo_evenWhenItEndedLongAgo() {
        SprintDateRange onlyTo = SprintDateRange.of(null, TO);

        assertThat(onlyTo.includes(at("2020-01-01T09:00:00Z"), at("2020-01-14T17:00:00Z"))).isTrue();
        assertThat(onlyTo.includes(at("2026-11-20T09:00:00Z"), null)).isTrue();
    }

    @Test
    void onlyTo_excludesSprintStartedAfterTo() {
        SprintDateRange onlyTo = SprintDateRange.of(null, TO);

        assertThat(onlyTo.includes(at("2026-11-21T09:00:00Z"), null)).isFalse();
    }

    @Test
    void noBounds_isUnbounded_andIncludesEverySprint_alsoNotStarted() {
        SprintDateRange none = SprintDateRange.of(null, null);

        assertThat(none.isUnbounded()).isTrue();
        assertThat(none.includes(null, null)).isTrue();
        assertThat(none.includes(at("2020-01-01T09:00:00Z"), at("2020-01-14T17:00:00Z"))).isTrue();
        assertThat(none.includes(at("2030-01-01T09:00:00Z"), null)).isTrue();
    }

    @Test
    void rangeWithAnyBound_isNotUnbounded() {
        assertThat(SprintDateRange.of(FROM, null).isUnbounded()).isFalse();
        assertThat(SprintDateRange.of(null, TO).isUnbounded()).isFalse();
        assertThat(RANGE.isUnbounded()).isFalse();
    }

    // --- time zone: days are calculated in UTC ---

    @Test
    void utcBoundary_sameMomentWrittenWithDifferentOffsets_isTheSameUtcDay() {
        // both are 2026-03-10T23:30Z, i.e. the UTC day 2026-03-10, although the second one is written as March 11
        ZonedDateTime utc = at("2026-03-10T23:30:00+00:00");
        ZonedDateTime plusOne = at("2026-03-11T00:30:00+01:00");
        SprintDateRange endingOnMarch10 = SprintDateRange.of(null, LocalDate.parse("2026-03-10"));

        assertThat(endingOnMarch10.includes(utc, null)).isTrue();
        assertThat(endingOnMarch10.includes(plusOne, null)).isTrue();
    }

    @Test
    void utcBoundary_endDateWrittenAsNextLocalDay_endsOnThePreviousUtcDay() {
        // ends at 2026-03-10T23:30Z, so it does not reach a range starting on March 11
        SprintDateRange fromMarch11 = SprintDateRange.of(LocalDate.parse("2026-03-11"), null);

        assertThat(fromMarch11.includes(at("2026-03-01T09:00:00Z"), at("2026-03-11T00:30:00+01:00"))).isFalse();
        assertThat(fromMarch11.includes(at("2026-03-01T09:00:00Z"), at("2026-03-11T00:30:00+00:00"))).isTrue();
    }

    @Test
    void utcBoundary_startJustAfterUtcMidnight_isTheNextUtcDay() {
        // 2026-03-11T00:30Z is March 11 in UTC, so it starts after a range ending on March 10
        SprintDateRange endingOnMarch10 = SprintDateRange.of(null, LocalDate.parse("2026-03-10"));

        assertThat(endingOnMarch10.includes(at("2026-03-11T00:30:00+00:00"), null)).isFalse();
    }

    // --- validation ---

    @Test
    void fromAfterTo_throwsInvalidRequest() {
        assertThatThrownBy(() -> SprintDateRange.of(TO, FROM))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage(SPRINT_DATE_RANGE_INVALID);
    }

    @Test
    void fromAfterTo_isRejectedAlsoByTheConstructor() {
        assertThatThrownBy(() -> new SprintDateRange(FROM.plusDays(1), FROM))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage(SPRINT_DATE_RANGE_INVALID);
    }

    @Test
    void oneDayRange_isValid_andIncludesSprintsOverlappingThatDay() {
        SprintDateRange oneDay = SprintDateRange.of(FROM, FROM);

        assertThat(oneDay.includes(at("2026-11-10T23:00:00Z"), null)).isTrue();
        assertThat(oneDay.includes(at("2026-11-01T09:00:00Z"), at("2026-11-10T00:30:00Z"))).isTrue();
        assertThat(oneDay.includes(at("2026-11-01T09:00:00Z"), at("2026-11-09T23:59:00Z"))).isFalse();
        assertThat(oneDay.includes(at("2026-11-11T00:00:00Z"), null)).isFalse();
    }

    // --- sprint entity ---

    @Test
    void includesSprint_usesActualStartAndEnd_notPlannedStart() {
        Sprint plannedInRangeStartedLater = Sprint.builder()
                .startDate(at("2026-11-15T09:00:00Z"))
                .startedAt(at("2026-11-25T09:00:00Z"))
                .build();
        Sprint finishedInRange = Sprint.builder()
                .startedAt(at("2026-11-05T09:00:00Z"))
                .endDate(at("2026-11-12T17:00:00Z"))
                .build();

        assertThat(RANGE.includes(plannedInRangeStartedLater)).isFalse();
        assertThat(RANGE.includes(finishedInRange)).isTrue();
    }

    private static ZonedDateTime at(String isoDateTime) {
        return ZonedDateTime.parse(isoDateTime);
    }
}
