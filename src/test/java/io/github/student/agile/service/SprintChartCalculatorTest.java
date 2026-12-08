package io.github.student.agile.service;

import io.github.student.agile.resource.domain.SprintChartPoint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;

import static io.github.student.agile.builder.SprintIssueEventBuilder.createSprintIssueEvent;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMPLETED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.REMOVED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.SCOPE_AT_START;
import static io.github.student.agile.resource.service.SprintChartCalculator.calculateDailyPoints;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class SprintChartCalculatorTest {

    private static final LocalDate FIRST_DAY = LocalDate.of(2026, 1, 5);
    private static final LocalDate SECOND_DAY = FIRST_DAY.plusDays(1);
    private static final LocalDate LAST_DAY = FIRST_DAY.plusDays(2);

    @Test
    @DisplayName("given sprint lasting three days, when calculating points, then returns one point per day in chronological order")
    void shouldReturnOnePointPerDayInChronologicalOrderWhenSprintLastsThreeDays() {
        List<SprintIssueEvent> events = List.of(scopeAtStart(1, 5));

        List<SprintChartPoint> points = calculateDailyPoints(events, FIRST_DAY, LAST_DAY);

        assertThat(points).extracting(SprintChartPoint::date).containsExactly(FIRST_DAY, SECOND_DAY, LAST_DAY);
    }

    @Test
    @DisplayName("given no events, when calculating points, then every point has zero scope and zero completed work")
    void shouldReturnZeroPointsWhenThereAreNoEvents() {
        List<SprintIssueEvent> events = List.of();

        List<SprintChartPoint> points = calculateDailyPoints(events, FIRST_DAY, LAST_DAY);

        assertThat(points).extracting(SprintChartPoint::totalScope, SprintChartPoint::completed)
                .containsOnly(tuple(0, 0));
    }

    @Test
    @DisplayName("given issues without estimation, when calculating points, then they count as zero points")
    void shouldCountIssueAsZeroPointsWhenEstimationIsMissing() {
        List<SprintIssueEvent> events = List.of(
                scopeAtStart(1, null),
                completed(1, null, SECOND_DAY));

        List<SprintChartPoint> points = calculateDailyPoints(events, FIRST_DAY, LAST_DAY);

        assertThat(points).extracting(SprintChartPoint::remaining).containsExactly(0, 0, 0);
    }

    @Test
    @DisplayName("given issue completed on second day, when calculating points, then remaining work drops from that day")
    void shouldDecreaseRemainingWorkWhenIssueIsCompleted() {
        List<SprintIssueEvent> events = List.of(
                scopeAtStart(1, 5),
                scopeAtStart(2, 3),
                completed(1, 5, SECOND_DAY));

        List<SprintChartPoint> points = calculateDailyPoints(events, FIRST_DAY, LAST_DAY);

        assertThat(points).extracting(SprintChartPoint::remaining).containsExactly(8, 3, 3);
    }

    @Test
    @DisplayName("given issue completed on second day, when calculating points, then completed work accumulates from that day")
    void shouldAccumulateCompletedWorkWhenIssueIsCompleted() {
        List<SprintIssueEvent> events = List.of(
                scopeAtStart(1, 5),
                scopeAtStart(2, 3),
                completed(1, 5, SECOND_DAY),
                completed(2, 3, LAST_DAY));

        List<SprintChartPoint> points = calculateDailyPoints(events, FIRST_DAY, LAST_DAY);

        assertThat(points).extracting(SprintChartPoint::completed).containsExactly(0, 5, 8);
    }

    @Test
    @DisplayName("given issue added on second day, when calculating points, then total scope grows from that day")
    void shouldIncreaseTotalScopeWhenIssueIsAddedDuringSprint() {
        List<SprintIssueEvent> events = List.of(
                scopeAtStart(1, 5),
                added(2, 3, SECOND_DAY));

        List<SprintChartPoint> points = calculateDailyPoints(events, FIRST_DAY, LAST_DAY);

        assertThat(points).extracting(SprintChartPoint::totalScope).containsExactly(5, 8, 8);
    }

    @Test
    @DisplayName("given issue removed on second day, when calculating points, then total scope shrinks from that day")
    void shouldDecreaseTotalScopeWhenIssueIsRemovedDuringSprint() {
        List<SprintIssueEvent> events = List.of(
                scopeAtStart(1, 5),
                scopeAtStart(2, 3),
                removed(2, 3, SECOND_DAY));

        List<SprintChartPoint> points = calculateDailyPoints(events, FIRST_DAY, LAST_DAY);

        assertThat(points).extracting(SprintChartPoint::totalScope).containsExactly(8, 5, 5);
    }

    @Test
    @DisplayName("given completed issue removed later, when calculating points, then it leaves both scope and completed work")
    void shouldRemoveCompletedWorkWhenCompletedIssueIsRemoved() {
        List<SprintIssueEvent> events = List.of(
                scopeAtStart(1, 5),
                completed(1, 5, FIRST_DAY),
                removed(1, 5, SECOND_DAY));

        List<SprintChartPoint> points = calculateDailyPoints(events, FIRST_DAY, LAST_DAY);

        assertThat(points).extracting(SprintChartPoint::completed).containsExactly(5, 0, 0);
    }

    @Test
    @DisplayName("given events in random order, when calculating points, then they are applied chronologically")
    void shouldApplyEventsChronologicallyWhenEventsAreUnordered() {
        List<SprintIssueEvent> events = List.of(
                removed(1, 5, LAST_DAY),
                added(1, 5, SECOND_DAY));

        List<SprintChartPoint> points = calculateDailyPoints(events, FIRST_DAY, LAST_DAY);

        assertThat(points).extracting(SprintChartPoint::totalScope).containsExactly(0, 5, 0);
    }

    @Test
    @DisplayName("given event after last day, when calculating points, then it is ignored")
    void shouldIgnoreEventWhenItHappensAfterLastDay() {
        List<SprintIssueEvent> events = List.of(
                scopeAtStart(1, 5),
                completed(1, 5, LAST_DAY.plusDays(1)));

        List<SprintChartPoint> points = calculateDailyPoints(events, FIRST_DAY, LAST_DAY);

        assertThat(points).extracting(SprintChartPoint::remaining).containsExactly(5, 5, 5);
    }

    @Test
    @DisplayName("given last day before first day, when calculating points, then returns no points")
    void shouldReturnNoPointsWhenLastDayIsBeforeFirstDay() {
        List<SprintIssueEvent> events = List.of(scopeAtStart(1, 5));

        List<SprintChartPoint> points = calculateDailyPoints(events, LAST_DAY, FIRST_DAY);

        assertThat(points).isEmpty();
    }

    @Test
    @DisplayName("given completed work larger than scope, when reading remaining work, then it is never negative")
    void shouldNeverReturnNegativeRemainingWorkWhenCompletedExceedsScope() {
        SprintChartPoint point = new SprintChartPoint(FIRST_DAY, 3, 5);

        int remaining = point.remaining();

        assertThat(remaining).isZero();
    }

    private static SprintIssueEvent scopeAtStart(Integer issueId, Integer estimation) {
        return createSprintIssueEvent(issueId, SCOPE_AT_START, estimation, startOf(FIRST_DAY));
    }

    private static SprintIssueEvent added(Integer issueId, Integer estimation, LocalDate day) {
        return createSprintIssueEvent(issueId, ADDED, estimation, middayOf(day));
    }

    private static SprintIssueEvent removed(Integer issueId, Integer estimation, LocalDate day) {
        return createSprintIssueEvent(issueId, REMOVED, estimation, middayOf(day));
    }

    private static SprintIssueEvent completed(Integer issueId, Integer estimation, LocalDate day) {
        return createSprintIssueEvent(issueId, COMPLETED, estimation, middayOf(day).plusHours(1));
    }

    private static ZonedDateTime startOf(LocalDate day) {
        return day.atTime(9, 0).atZone(ZoneOffset.UTC);
    }

    private static ZonedDateTime middayOf(LocalDate day) {
        return day.atTime(12, 0).atZone(ZoneOffset.UTC);
    }
}
