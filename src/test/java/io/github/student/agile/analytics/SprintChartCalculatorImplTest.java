package io.github.student.agile.analytics;

import io.github.student.agile.resource.analytics.SprintChartCalculatorImpl;
import io.github.student.agile.resource.analytics.SprintChartPoint;
import io.github.student.agile.resource.analytics.SprintMetricsCalculatorImpl;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.domain.dictionary.SprintEventType;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.function.ToIntFunction;

import static io.github.student.agile.resource.domain.dictionary.SprintEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.COMPLETED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.ESTIMATION_CHANGED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.REMOVED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.SCOPE_AT_START;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SprintChartCalculatorImplTest {

    // 5-day sprint: points at start, 2026-11-03..06 00:00 UTC and end (6 points)
    private static final ZonedDateTime START = day(2, 9);
    private static final ZonedDateTime END = day(6, 17);
    private static final ZonedDateTime NOW = day(4, 12);

    private final SprintChartCalculatorImpl calculator =
            new SprintChartCalculatorImpl(Clock.fixed(NOW.toInstant(), ZoneOffset.UTC));
    private final Sprint sprint = Sprint.builder().id(1).name("Sprint 1").startedAt(START).endDate(END).build();

    // --- no points ---

    @Test
    void noHistory_returnsEmptyList() {
        assertEquals(List.of(), calculator.calculatePoints(sprint, List.of()));
    }

    @Test
    void startNotRecorded_returnsEmptyList() {
        List<SprintIssueEvent> events = List.of(
                event(1, ADDED, 5, day(3, 10)),
                event(1, COMPLETED, 5, day(4, 10)));

        assertEquals(List.of(), calculator.calculatePoints(sprint, events));
    }

    @Test
    void sprintNotStarted_returnsEmptyList() {
        Sprint notStarted = Sprint.builder().id(1).name("Sprint 1").build();
        List<SprintIssueEvent> events = List.of(event(1, SCOPE_AT_START, 5, START));

        assertEquals(List.of(), calculator.calculatePoints(notStarted, events));
    }

    @Test
    void eventsOfOtherSprint_areRejected() {
        Sprint anotherSprint = Sprint.builder().id(2).name("Sprint 2").build();
        SprintIssueEvent eventOfAnotherSprint = SprintIssueEvent.builder()
                .sprint(anotherSprint)
                .issueId(2)
                .eventType(SCOPE_AT_START)
                .estimation(5)
                .occurredAt(START)
                .build();
        List<SprintIssueEvent> events = List.of(event(1, SCOPE_AT_START, 3, START), eventOfAnotherSprint);

        assertThrows(IllegalArgumentException.class, () -> calculator.calculatePoints(sprint, events));
    }

    // --- chart points ---

    @Test
    void firstPointIsSprintStartWithInitialScope() {
        List<SprintIssueEvent> events = List.of(
                event(1, SCOPE_AT_START, 3, START),
                event(2, SCOPE_AT_START, 5, START));

        SprintChartPoint first = calculator.calculatePoints(sprint, events).getFirst();

        assertEquals(START, first.timestamp());
        assertEquals(8, first.totalScope());
        assertEquals(8, first.remainingWork());
        assertEquals(0, first.completedWork());
    }

    @Test
    void pointsAtEveryUtcMidnightAndAtEnd() {
        List<SprintChartPoint> points = calculator.calculatePoints(sprint, List.of(event(1, SCOPE_AT_START, 5, START)));

        assertEquals(List.of(START, day(3, 0), day(4, 0), day(5, 0), day(6, 0), END), timestamps(points));
    }

    @Test
    void sprintStartedAndStoppedSameDay_returnsTwoPoints() {
        Sprint oneDay = Sprint.builder().id(1).name("Sprint 1").startedAt(START).endDate(day(2, 17)).build();

        List<SprintChartPoint> points = calculator.calculatePoints(oneDay, List.of(event(1, SCOPE_AT_START, 5, START)));

        assertEquals(List.of(START, day(2, 17)), timestamps(points));
    }

    @Test
    void ongoingSprint_lastPointIsNow() {
        Sprint ongoing = Sprint.builder().id(1).name("Sprint 1").startedAt(START).build();

        List<SprintChartPoint> points = calculator.calculatePoints(ongoing, List.of(event(1, SCOPE_AT_START, 5, START)));

        assertEquals(List.of(START, day(3, 0), day(4, 0), NOW), timestamps(points));
    }

    @Test
    void eventBeforeUtcMidnight_isInThatMidnightPoint() {
        // 2026-11-03T00:30+01:00 is 2026-11-02T23:30Z, so it belongs to the 2026-11-03T00:00Z point
        List<SprintIssueEvent> events = List.of(
                event(1, SCOPE_AT_START, 5, START),
                event(1, COMPLETED, 5, ZonedDateTime.parse("2026-11-03T00:30:00+01:00")));

        List<SprintChartPoint> points = calculator.calculatePoints(sprint, events);

        assertEquals(day(3, 0), points.get(1).timestamp());
        assertEquals(List.of(0, 5, 5, 5, 5, 5), values(points, SprintChartPoint::completedWork));
    }

    @Test
    void eventAtUtcMidnight_isInThatMidnightPoint() {
        List<SprintIssueEvent> events = List.of(
                event(1, SCOPE_AT_START, 5, START),
                event(1, COMPLETED, 5, day(3, 0)));

        List<SprintChartPoint> points = calculator.calculatePoints(sprint, events);

        assertEquals(List.of(0, 5, 5, 5, 5, 5), values(points, SprintChartPoint::completedWork));
    }

    // --- values ---

    @Test
    void sprintWithoutEstimatedIssues_returnsZeroValues() {
        List<SprintIssueEvent> events = List.of(
                event(1, SCOPE_AT_START, null, START),
                event(2, SCOPE_AT_START, null, START),
                event(1, COMPLETED, null, day(3, 10)));

        List<SprintChartPoint> points = calculator.calculatePoints(sprint, events);

        assertEquals(List.of(0, 0, 0, 0, 0, 0), values(points, SprintChartPoint::totalScope));
        assertEquals(List.of(0, 0, 0, 0, 0, 0), values(points, SprintChartPoint::completedWork));
        assertEquals(List.of(0, 0, 0, 0, 0, 0), values(points, SprintChartPoint::remainingWork));
    }

    @Test
    void issueAddedDuringSprint_increasesRemainingWork() {
        List<SprintIssueEvent> events = List.of(
                event(1, SCOPE_AT_START, 5, START),
                event(2, ADDED, 3, day(3, 10)));

        List<SprintChartPoint> points = calculator.calculatePoints(sprint, events);

        assertEquals(List.of(5, 5, 8, 8, 8, 8), values(points, SprintChartPoint::totalScope));
        assertEquals(List.of(5, 5, 8, 8, 8, 8), values(points, SprintChartPoint::remainingWork));
    }

    @Test
    void issueEstimatedDuringSprint_increasesScope() {
        List<SprintIssueEvent> events = List.of(
                event(1, SCOPE_AT_START, null, START),
                event(1, ESTIMATION_CHANGED, 5, day(3, 10)));

        List<SprintChartPoint> points = calculator.calculatePoints(sprint, events);

        assertEquals(List.of(0, 0, 5, 5, 5, 5), values(points, SprintChartPoint::totalScope));
        assertEquals(List.of(0, 0, 5, 5, 5, 5), values(points, SprintChartPoint::remainingWork));
    }

    @Test
    void issueRemovedDuringSprint_reducesScope() {
        List<SprintIssueEvent> events = List.of(
                event(1, SCOPE_AT_START, 5, START),
                event(2, SCOPE_AT_START, 3, START),
                event(2, REMOVED, 3, day(3, 10)));

        List<SprintChartPoint> points = calculator.calculatePoints(sprint, events);

        assertEquals(List.of(8, 8, 5, 5, 5, 5), values(points, SprintChartPoint::totalScope));
        assertEquals(List.of(8, 8, 5, 5, 5, 5), values(points, SprintChartPoint::remainingWork));
    }

    @Test
    void estimationIncreasedBeforeCompletion_endsAtZero() {
        List<SprintIssueEvent> events = List.of(
                event(1, SCOPE_AT_START, 3, START),
                event(1, ESTIMATION_CHANGED, 8, day(3, 10)),
                event(1, COMPLETED, 8, day(4, 10)));

        List<SprintChartPoint> points = calculator.calculatePoints(sprint, events);

        assertEquals(List.of(3, 3, 8, 0, 0, 0), values(points, SprintChartPoint::remainingWork));
        assertEquals(List.of(0, 0, 0, 8, 8, 8), values(points, SprintChartPoint::completedWork));
    }

    @Test
    void estimationDecreasedBeforeCompletion_endsAtZero() {
        List<SprintIssueEvent> events = List.of(
                event(1, SCOPE_AT_START, 8, START),
                event(1, ESTIMATION_CHANGED, 3, day(3, 10)),
                event(1, COMPLETED, 3, day(4, 10)));

        List<SprintChartPoint> points = calculator.calculatePoints(sprint, events);

        assertEquals(List.of(8, 8, 3, 0, 0, 0), values(points, SprintChartPoint::remainingWork));
        assertEquals(List.of(0, 0, 0, 3, 3, 3), values(points, SprintChartPoint::completedWork));
    }

    @Test
    void estimationChangeAfterCompletion_isIgnored() {
        List<SprintIssueEvent> events = List.of(
                event(1, SCOPE_AT_START, 5, START),
                event(1, COMPLETED, 5, day(3, 10)),
                event(1, ESTIMATION_CHANGED, 8, day(4, 10)));

        List<SprintChartPoint> points = calculator.calculatePoints(sprint, events);

        assertEquals(List.of(5, 5, 5, 5, 5, 5), values(points, SprintChartPoint::totalScope));
        assertEquals(List.of(0, 0, 5, 5, 5, 5), values(points, SprintChartPoint::completedWork));
        assertEquals(List.of(5, 5, 0, 0, 0, 0), values(points, SprintChartPoint::remainingWork));
    }

    @Test
    void completedIssueRemoved_isExcluded() {
        List<SprintIssueEvent> events = List.of(
                event(1, SCOPE_AT_START, 5, START),
                event(2, SCOPE_AT_START, 3, START),
                event(1, COMPLETED, 5, day(3, 10)),
                event(1, REMOVED, 5, day(4, 10)));

        List<SprintChartPoint> points = calculator.calculatePoints(sprint, events);

        assertEquals(List.of(8, 8, 8, 3, 3, 3), values(points, SprintChartPoint::totalScope));
        assertEquals(List.of(0, 0, 5, 0, 0, 0), values(points, SprintChartPoint::completedWork));
        assertEquals(List.of(8, 8, 3, 3, 3, 3), values(points, SprintChartPoint::remainingWork));
    }

    @Test
    void fullyCompletedSprint_endsWithZeroRemainingWork() {
        List<SprintIssueEvent> events = List.of(
                event(1, SCOPE_AT_START, 5, START),
                event(2, ADDED, 3, day(3, 10)),
                event(1, COMPLETED, 5, day(4, 10)),
                event(2, COMPLETED, 3, day(5, 10)));

        List<SprintChartPoint> points = calculator.calculatePoints(sprint, events);
        SprintChartPoint last = points.getLast();

        assertEquals(0, last.remainingWork());
        assertEquals(8, last.completedWork());
        assertEquals(8, last.totalScope());
    }

    // --- consistency ---

    @Test
    void lastCompletedWorkEqualsVelocity() {
        List<SprintIssueEvent> events = mixedHistory();

        List<SprintChartPoint> points = calculator.calculatePoints(sprint, events);
        int velocity = new SprintMetricsCalculatorImpl().calculate(sprint, List.of(), events).velocity();

        assertEquals(13, velocity);
        assertEquals(velocity, points.getLast().completedWork());
    }

    @Test
    void pointsAreChronologicalAndNonNegative() {
        List<SprintChartPoint> points = calculator.calculatePoints(sprint, mixedHistory());

        for (int i = 0; i < points.size(); i++) {
            SprintChartPoint point = points.get(i);
            assertTrue(point.remainingWork() >= 0);
            assertTrue(point.completedWork() >= 0);
            assertTrue(point.totalScope() >= 0);
            if (i > 0) {
                assertTrue(point.timestamp().isAfter(points.get(i - 1).timestamp()));
            }
        }
    }

    // --- helpers ---

    /** Additions, removals and estimation changes before and after completion; velocity = 3 + 2 + 8 = 13. */
    private List<SprintIssueEvent> mixedHistory() {
        return List.of(
                event(1, SCOPE_AT_START, 3, START),
                event(2, SCOPE_AT_START, 5, START),
                event(3, SCOPE_AT_START, null, START),
                event(4, ADDED, 2, day(3, 10)),
                event(2, ESTIMATION_CHANGED, 8, day(3, 11)),
                event(1, COMPLETED, 3, day(4, 10)),
                event(4, COMPLETED, 2, day(4, 11)),
                event(1, ESTIMATION_CHANGED, 8, day(5, 10)),
                event(3, REMOVED, null, day(5, 11)),
                event(2, COMPLETED, 8, day(5, 12)),
                event(5, ADDED, 1, day(6, 10)));
    }

    private static ZonedDateTime day(int dayOfMonth, int hour) {
        return ZonedDateTime.of(2026, 11, dayOfMonth, hour, 0, 0, 0, ZoneOffset.UTC);
    }

    private SprintIssueEvent event(Integer issueId, SprintEventType type, Integer estimation, ZonedDateTime occurredAt) {
        return SprintIssueEvent.builder()
                .sprint(sprint)
                .issueId(issueId)
                .eventType(type)
                .estimation(estimation)
                .occurredAt(occurredAt)
                .build();
    }

    private static List<ZonedDateTime> timestamps(List<SprintChartPoint> points) {
        return points.stream().map(SprintChartPoint::timestamp).toList();
    }

    private static List<Integer> values(List<SprintChartPoint> points, ToIntFunction<SprintChartPoint> value) {
        return points.stream().map(value::applyAsInt).toList();
    }
}
