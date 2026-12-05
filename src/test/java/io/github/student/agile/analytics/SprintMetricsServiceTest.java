package io.github.student.agile.analytics;

import io.github.student.agile.analytics.domain.SprintEvent;
import io.github.student.agile.analytics.domain.SprintEventType;
import io.github.student.agile.analytics.repository.SprintEventRepository;
import io.github.student.agile.analytics.repository.SprintIssueTotals;
import io.github.student.agile.analytics.repository.SprintIssueTotalsRepository;
import io.github.student.agile.analytics.service.SprintMetrics;
import io.github.student.agile.analytics.service.SprintMetricsServiceImpl;
import io.github.student.agile.resource.domain.Sprint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static io.github.student.agile.analytics.domain.SprintEventType.ADDED;
import static io.github.student.agile.analytics.domain.SprintEventType.COMPLETED;
import static io.github.student.agile.analytics.domain.SprintEventType.ESTIMATION_CHANGED;
import static io.github.student.agile.analytics.domain.SprintEventType.REMOVED;
import static io.github.student.agile.analytics.domain.SprintEventType.STATUS_CHANGED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SprintMetricsServiceTest {

    private static final Instant START = Instant.parse("2026-03-02T09:00:00Z");
    private static final Instant LATER = Instant.parse("2026-03-03T10:00:00Z");
    private static final Instant END = Instant.parse("2026-03-05T15:00:00Z");

    private final SprintEventRepository eventRepository = mock(SprintEventRepository.class);
    private final SprintIssueTotalsRepository totalsRepository = mock(SprintIssueTotalsRepository.class);

    private SprintMetricsServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new SprintMetricsServiceImpl(eventRepository, totalsRepository);
    }

    @Test
    void noSprints_returnsEmptyMapWithoutQueries() {

        assertEquals(Map.of(), service.calculate(List.of()));

        verifyNoInteractions(eventRepository, totalsRepository);
    }

    @Test
    void sprintWithoutIssues_hasZeroMetrics() {

        assertEquals(new SprintMetrics(false, null, 0, 0, 0, 0), service.calculate(plannedSprint(1)));
    }

    @Test
    void unfinishedIssues_doNotRaiseVelocity() {

        givenEvents(
                event(1, 10, ADDED, 5, START),
                event(1, 11, ADDED, 3, START),
                event(1, 10, STATUS_CHANGED, 5, LATER));

        assertEquals(new SprintMetrics(true, 2, 0, 2, 0, 8), service.calculate(activeSprint(1)));
    }

    @Test
    void missingAndNegativeEstimation_countAsIssuesWithZeroPoints() {

        givenEvents(
                event(1, 10, ADDED, null, START),
                event(1, 11, ADDED, -4, START),
                event(1, 12, ADDED, null, START),
                event(1, 10, COMPLETED, null, LATER),
                event(1, 11, COMPLETED, -4, LATER));

        assertEquals(new SprintMetrics(true, 3, 2, 1, 0, 0), service.calculate(activeSprint(1)));
    }

    @Test
    void estimation_comesFromTheLatestEventOfTheIssue() {

        givenEvents(
                event(1, 10, ADDED, 5, START),
                event(1, 11, ADDED, 3, START),
                event(1, 10, ESTIMATION_CHANGED, 8, LATER),
                event(1, 11, ESTIMATION_CHANGED, null, LATER),
                event(1, 10, COMPLETED, 8, LATER));

        assertEquals(new SprintMetrics(true, 2, 1, 1, 8, 0), service.calculate(activeSprint(1)));
    }

    @Test
    void scopeChanges_areApplied() {

        givenEvents(
                event(1, 10, ADDED, 5, START),
                event(1, 11, ADDED, 3, START),
                event(1, 10, COMPLETED, 5, LATER),
                event(1, 10, REMOVED, 5, LATER),
                event(1, 11, REMOVED, 3, LATER),
                event(1, 11, ADDED, 3, LATER),
                event(1, 12, ADDED, 2, LATER),
                event(1, 12, COMPLETED, 2, LATER),
                event(1, 10, ESTIMATION_CHANGED, 13, LATER));

        assertEquals(new SprintMetrics(true, 2, 1, 1, 2, 3), service.calculate(activeSprint(1)));
    }

    @Test
    void finishedSprint_ignoresEventsAfterItsEnd() {

        givenEvents(
                event(1, 10, ADDED, 5, START),
                event(1, 10, COMPLETED, 5, END),
                event(1, 10, ESTIMATION_CHANGED, 13, END.plusMillis(1)),
                event(1, 11, ADDED, 3, END.plusSeconds(60)));

        assertEquals(new SprintMetrics(true, 1, 1, 0, 5, 0), service.calculate(finishedSprint(1)));
    }

    @Test
    void logWithoutInitialScope_isNotUsed() {

        givenEvents(event(1, 10, ADDED, 5, LATER), event(1, 10, COMPLETED, 5, LATER));
        givenTotals(totals(1, 2, 0, 7, 0));

        assertEquals(new SprintMetrics(false, null, 0, 2, 0, 7), service.calculate(activeSprint(1)));
    }

    @Test
    void sprintWithoutStartDate_hasNoHistory() {

        Sprint sprint = activeSprint(1);
        sprint.setStartDate(null);
        givenEvents(event(1, 10, ADDED, 5, START));

        assertEquals(new SprintMetrics(false, null, 0, 0, 0, 0), service.calculate(sprint));
    }

    @Test
    void plannedAndActiveSprintWithoutHistory_useCurrentIssues() {

        givenTotals(totals(1, 3, 1, 8, 5), totals(2, 1, 1, 2, 2));

        Map<Integer, SprintMetrics> metrics = service.calculate(List.of(plannedSprint(1), activeSprint(2)));

        assertEquals(new SprintMetrics(false, null, 1, 2, 5, 3), metrics.get(1));
        assertEquals(new SprintMetrics(false, null, 1, 0, 2, 0), metrics.get(2));
    }

    @Test
    void finishedSprintWithoutHistory_reportsOnlyCompletedWork() {

        givenTotals(totals(1, 2, 2, 8, 8));

        assertEquals(new SprintMetrics(false, null, 2, null, 8, null), service.calculate(finishedSprint(1)));
        assertEquals(new SprintMetrics(false, null, 0, null, 0, null), service.calculate(finishedSprint(2)));
    }

    @Test
    void manySprints_areLoadedInBulkAndNotMixed() {

        givenEvents(
                event(1, 10, ADDED, 5, START),
                event(2, 20, ADDED, 3, START),
                event(1, 10, COMPLETED, 5, LATER));
        givenTotals(totals(3, 1, 1, 13, 13));

        Map<Integer, SprintMetrics> metrics = service.calculate(
                List.of(finishedSprint(1), activeSprint(2), plannedSprint(3)));

        assertEquals(new SprintMetrics(true, 1, 1, 0, 5, 0), metrics.get(1));
        assertEquals(new SprintMetrics(true, 1, 0, 1, 0, 3), metrics.get(2));
        assertEquals(new SprintMetrics(false, null, 1, 0, 13, 0), metrics.get(3));
        verify(eventRepository, times(1)).findAllBySprintIdInOrderByOccurredAtAscIdAsc(anyCollection());
        verify(totalsRepository, times(1)).findTotalsBySprintIds(anyCollection(), any());
    }

    private void givenEvents(SprintEvent... events) {
        when(eventRepository.findAllBySprintIdInOrderByOccurredAtAscIdAsc(anyCollection()))
                .thenReturn(List.of(events));
    }

    private void givenTotals(SprintIssueTotals... totals) {
        when(totalsRepository.findTotalsBySprintIds(anyCollection(), any())).thenReturn(List.of(totals));
    }

    private static SprintEvent event(
            int sprintId, int issueId, SprintEventType type, Integer estimation, Instant occurredAt) {
        return SprintEvent.builder()
                .sprintId(sprintId)
                .issueId(issueId)
                .type(type)
                .estimation(estimation)
                .occurredAt(occurredAt)
                .build();
    }

    private static SprintIssueTotals totals(
            int sprintId, long issues, long completed, long points, long completedPoints) {
        SprintIssueTotals totals = mock(SprintIssueTotals.class);
        when(totals.getSprintId()).thenReturn(sprintId);
        when(totals.getIssueCount()).thenReturn(issues);
        when(totals.getCompletedCount()).thenReturn(completed);
        when(totals.getTotalPoints()).thenReturn(points);
        when(totals.getCompletedPoints()).thenReturn(completedPoints);
        return totals;
    }

    private static Sprint plannedSprint(int id) {
        return Sprint.builder().id(id).active(false).isDone(false).build();
    }

    private static Sprint activeSprint(int id) {
        return Sprint.builder().id(id).active(true).isDone(false).startDate(START.atZone(ZoneOffset.UTC)).build();
    }

    private static Sprint finishedSprint(int id) {
        Sprint sprint = activeSprint(id);
        sprint.setActive(false);
        sprint.setIsDone(true);
        sprint.setEndDate(END.atZone(ZoneOffset.UTC));
        return sprint;
    }
}
