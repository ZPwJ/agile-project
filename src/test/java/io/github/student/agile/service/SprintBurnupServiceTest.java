package io.github.student.agile.service;

import io.github.student.agile.exception.definition.SprintNotFoundException;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintScopeEvent;
import io.github.student.agile.resource.domain.dictionary.SprintScopeEventType;
import io.github.student.agile.resource.dto.BurnupPointDTO;
import io.github.student.agile.resource.dto.SprintBurnupDTO;
import io.github.student.agile.resource.service.SprintAnalyticsData;
import io.github.student.agile.resource.service.SprintAnalyticsDataProvider;
import io.github.student.agile.resource.service.SprintBurnupServiceImpl;
import io.github.student.agile.resource.service.SprintIssueData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;

import static io.github.student.agile.resource.domain.dictionary.SprintScopeEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintScopeEventType.REMOVED;
import static io.github.student.agile.resource.domain.dictionary.SprintScopeEventType.START;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SprintBurnupServiceTest {

    private static final int SPRINT_ID = 20;
    private static final String SPRINT_START = "2026-12-01T09:00:00Z";
    private static final Instant NOW = Instant.parse("2026-12-03T12:00:00Z");

    @Mock
    private SprintAnalyticsDataProvider sprintAnalyticsDataProvider;

    private SprintBurnupServiceImpl sprintBurnupService;

    private Sprint sprint;

    @BeforeEach
    void setUp() {
        sprintBurnupService = new SprintBurnupServiceImpl(sprintAnalyticsDataProvider, Clock.fixed(NOW, ZoneOffset.UTC));

        sprint = Sprint.builder()
                .id(SPRINT_ID)
                .name("Sprint 1")
                .active(true)
                .isDone(false)
                .startDate(time(SPRINT_START))
                .project(Project.builder().id(10).name("Test Project").build())
                .build();
    }

    @Test
    void returnsPointsInChronologicalOrderFromStartToNow() {
        SprintBurnupDTO result = burnup(
                List.of(issue(1, 5, false, null)),
                List.of(scopeEvent(SPRINT_ID, 1, START, 5, SPRINT_START)));

        assertEquals(List.of(
                Instant.parse("2026-12-01T09:00:00Z"),
                Instant.parse("2026-12-02T00:00:00Z"),
                Instant.parse("2026-12-03T00:00:00Z"),
                Instant.parse("2026-12-03T12:00:00Z")
        ), instants(result));
    }

    @Test
    void returnsSprintIdAndUnit() {
        SprintBurnupDTO result = burnup(List.of(), List.of());

        assertEquals(SPRINT_ID, result.getSprintId());
        assertEquals("STORY_POINTS", result.getUnit());
    }

    @Test
    void accumulatesCompletedWorkOverTime() {
        SprintBurnupDTO result = burnup(
                List.of(
                        issue(1, 5, true, time("2026-12-01T15:00:00Z")),
                        issue(2, 3, true, time("2026-12-02T10:00:00Z")),
                        issue(3, 8, false, null)),
                List.of(
                        scopeEvent(SPRINT_ID, 1, START, 5, SPRINT_START),
                        scopeEvent(SPRINT_ID, 2, START, 3, SPRINT_START),
                        scopeEvent(SPRINT_ID, 3, START, 8, SPRINT_START)));

        assertEquals(List.of(0, 5, 8, 8), completedWork(result));
        assertEquals(List.of(16, 16, 16, 16), totalScope(result));
        assertTrue(result.getScopeHistoryAvailable());
    }

    @Test
    void changesScopeWhenIssuesAreAddedAndRemoved() {
        SprintBurnupDTO result = burnup(
                List.of(
                        issue(1, 5, false, null),
                        issue(3, 8, false, null)),
                List.of(
                        scopeEvent(SPRINT_ID, 1, START, 5, SPRINT_START),
                        scopeEvent(SPRINT_ID, 2, START, 3, SPRINT_START),
                        scopeEvent(SPRINT_ID, 3, ADDED, 8, "2026-12-02T10:00:00Z"),
                        scopeEvent(SPRINT_ID, 2, REMOVED, 3, "2026-12-02T12:00:00Z")));

        assertEquals(List.of(8, 8, 13, 13), totalScope(result));
        assertEquals(List.of(0, 0, 0, 0), completedWork(result));
    }

    @Test
    void usesConstantScopeWhenThereIsNoScopeHistory() {
        SprintBurnupDTO result = burnup(
                List.of(
                        issue(1, 5, true, time("2026-12-02T10:00:00Z")),
                        issue(2, 3, false, null)),
                List.of());

        assertFalse(result.getScopeHistoryAvailable());
        assertEquals(List.of(8, 8, 8, 8), totalScope(result));
        assertEquals(List.of(0, 0, 5, 5), completedWork(result));
    }

    @Test
    void usesConstantScopeWhenHistoryHasNoStartEvent() {
        SprintBurnupDTO result = burnup(
                List.of(
                        issue(1, 5, true, time("2026-12-02T10:00:00Z")),
                        issue(2, 3, false, null),
                        issue(3, 8, false, null)),
                List.of(scopeEvent(SPRINT_ID, 3, ADDED, 8, "2026-12-02T10:00:00Z")));

        assertFalse(result.getScopeHistoryAvailable());
        assertEquals(List.of(16, 16, 16, 16), totalScope(result));
        assertEquals(List.of(0, 0, 5, 5), completedWork(result));
    }

    @Test
    void doesNotShiftCompletionByAddedEventWhenHistoryIsPartial() {
        SprintBurnupDTO result = burnup(
                List.of(issue(1, 5, true, time("2026-12-01T10:00:00Z"))),
                List.of(scopeEvent(SPRINT_ID, 1, ADDED, 5, "2026-12-02T10:00:00Z")));

        assertFalse(result.getScopeHistoryAvailable());
        assertEquals(List.of(0, 5, 5, 5), completedWork(result));
    }

    @Test
    void usesEstimationFromScopeEventForCompletedWork() {
        SprintBurnupDTO result = burnup(
                List.of(issue(1, 8, true, time("2026-12-02T10:00:00Z"))),
                List.of(scopeEvent(SPRINT_ID, 1, START, 5, SPRINT_START)));

        assertEquals(List.of(5, 5, 5, 5), totalScope(result));
        assertEquals(List.of(0, 0, 5, 5), completedWork(result));
    }

    @Test
    void usesIssueEstimationWhenIssueHasNoScopeEvent() {
        SprintBurnupDTO result = burnup(
                List.of(
                        issue(1, 5, false, null),
                        issue(2, 4, true, time("2026-12-02T10:00:00Z"))),
                List.of(scopeEvent(SPRINT_ID, 1, START, 5, SPRINT_START)));

        assertEquals(List.of(0, 0, 4, 4), completedWork(result));
    }

    @Test
    void handlesIssuesWithoutEstimation() {
        SprintBurnupDTO result = burnup(
                List.of(issue(1, 0, true, time("2026-12-02T10:00:00Z"))),
                List.of(scopeEvent(SPRINT_ID, 1, START, 0, SPRINT_START)));

        assertEquals(List.of(0, 0, 0, 0), completedWork(result));
        assertEquals(List.of(0, 0, 0, 0), totalScope(result));
    }

    @Test
    void handlesSprintWithoutIssues() {
        SprintBurnupDTO result = burnup(List.of(), List.of());

        assertEquals(4, result.getPoints().size());
        assertEquals(List.of(0, 0, 0, 0), completedWork(result));
        assertEquals(List.of(0, 0, 0, 0), totalScope(result));
        assertFalse(result.getScopeHistoryAvailable());
    }

    @Test
    void returnsNoPointsWhenSprintHasNotStarted() {
        sprint.setStartDate(null);

        SprintBurnupDTO result = burnup(List.of(), List.of());

        assertTrue(result.getPoints().isEmpty());
    }

    @Test
    void ignoresScopeEventsOfOtherSprints() {
        SprintBurnupDTO result = burnup(
                List.of(issue(1, 5, false, null)),
                List.of(
                        scopeEvent(SPRINT_ID, 1, START, 5, SPRINT_START),
                        scopeEvent(99, 50, START, 100, SPRINT_START)));

        assertTrue(result.getScopeHistoryAvailable());
        assertEquals(List.of(5, 5, 5, 5), totalScope(result));
    }

    @Test
    void treatsSprintAsHavingNoHistoryWhenOnlyOtherSprintsHaveEvents() {
        SprintBurnupDTO result = burnup(
                List.of(issue(1, 5, false, null)),
                List.of(scopeEvent(99, 50, START, 100, SPRINT_START)));

        assertFalse(result.getScopeHistoryAvailable());
        assertEquals(List.of(5, 5, 5, 5), totalScope(result));
    }

    @Test
    void countsIssueAsCompletedOnlyAfterItEnteredScope() {
        SprintBurnupDTO result = burnup(
                List.of(
                        issue(1, 5, true, time("2026-12-01T10:00:00Z")),
                        issue(2, 3, false, null)),
                List.of(
                        scopeEvent(SPRINT_ID, 2, START, 3, SPRINT_START),
                        scopeEvent(SPRINT_ID, 1, ADDED, 5, "2026-12-02T10:00:00Z")));

        assertEquals(List.of(3, 3, 8, 8), totalScope(result));
        assertEquals(List.of(0, 0, 5, 5), completedWork(result));
        for (BurnupPointDTO point : result.getPoints()) {
            assertTrue(point.getCompletedWork() <= point.getTotalScope());
        }
    }

    @Test
    void countsCompletedIssueWithoutCompletionDateOnlyAtSprintEnd() {
        SprintBurnupDTO result = burnup(
                List.of(issue(1, 5, true, null)),
                List.of(scopeEvent(SPRINT_ID, 1, START, 5, SPRINT_START)));

        assertEquals(List.of(0, 0, 0, 5), completedWork(result));
    }

    @Test
    void removesFromScopeTheEstimationThatWasAddedWhenEstimationWasLoweredBeforeRemoval() {
        SprintBurnupDTO result = burnup(
                List.of(),
                List.of(
                        scopeEvent(SPRINT_ID, 1, START, 5, SPRINT_START),
                        scopeEvent(SPRINT_ID, 1, REMOVED, 3, "2026-12-02T10:00:00Z")));

        assertEquals(List.of(5, 5, 0, 0), totalScope(result));
    }

    @Test
    void keepsOtherIssuesInScopeWhenEstimationWasRaisedBeforeRemoval() {
        SprintBurnupDTO result = burnup(
                List.of(issue(2, 3, false, null)),
                List.of(
                        scopeEvent(SPRINT_ID, 1, START, 5, SPRINT_START),
                        scopeEvent(SPRINT_ID, 2, START, 3, SPRINT_START),
                        scopeEvent(SPRINT_ID, 1, REMOVED, 8, "2026-12-02T10:00:00Z")));

        assertEquals(List.of(8, 8, 3, 3), totalScope(result));
    }

    @Test
    void countsReAddedIssueWithItsNewEstimation() {
        SprintBurnupDTO result = burnup(
                List.of(issue(1, 7, false, null)),
                List.of(
                        scopeEvent(SPRINT_ID, 1, START, 5, SPRINT_START),
                        scopeEvent(SPRINT_ID, 1, REMOVED, 5, "2026-12-02T10:00:00Z"),
                        scopeEvent(SPRINT_ID, 1, ADDED, 7, "2026-12-03T06:00:00Z")));

        assertEquals(List.of(5, 5, 0, 7), totalScope(result));
    }

    @Test
    void ignoresRemovedEventOfIssueThatNeverEnteredScope() {
        SprintBurnupDTO result = burnup(
                List.of(issue(1, 5, false, null)),
                List.of(
                        scopeEvent(SPRINT_ID, 1, START, 5, SPRINT_START),
                        scopeEvent(SPRINT_ID, 2, REMOVED, 10, "2026-12-02T10:00:00Z")));

        assertEquals(List.of(5, 5, 5, 5), totalScope(result));
    }

    @Test
    void neverReturnsNegativeScopeForNegativeEstimation() {
        SprintBurnupDTO result = burnup(
                List.of(issue(1, -4, false, null)),
                List.of(scopeEvent(SPRINT_ID, 1, START, -4, SPRINT_START)));

        assertEquals(List.of(0, 0, 0, 0), totalScope(result));
    }

    @Test
    void endsAtSprintEndDateForFinishedSprint() {
        sprint.setIsDone(true);
        sprint.setActive(false);
        sprint.setEndDate(time("2026-12-02T18:00:00Z"));

        SprintBurnupDTO result = burnup(
                List.of(issue(1, 5, true, time("2026-12-02T10:00:00Z"))),
                List.of(scopeEvent(SPRINT_ID, 1, START, 5, SPRINT_START)));

        assertEquals(List.of(
                Instant.parse("2026-12-01T09:00:00Z"),
                Instant.parse("2026-12-02T00:00:00Z"),
                Instant.parse("2026-12-02T18:00:00Z")
        ), instants(result));
        assertEquals(List.of(0, 0, 5), completedWork(result));
    }

    @Test
    void propagatesSprintNotFound() {
        when(sprintAnalyticsDataProvider.getSprintAnalyticsData(99)).thenThrow(new SprintNotFoundException());

        assertThrows(SprintNotFoundException.class, () -> sprintBurnupService.getSprintBurnup(99));
    }

    private SprintBurnupDTO burnup(List<SprintIssueData> issues, List<SprintScopeEvent> events) {
        when(sprintAnalyticsDataProvider.getSprintAnalyticsData(SPRINT_ID))
                .thenReturn(new SprintAnalyticsData(sprint, issues, events));
        return sprintBurnupService.getSprintBurnup(SPRINT_ID);
    }

    private SprintIssueData issue(int id, int estimation, boolean completed, ZonedDateTime completedAt) {
        return new SprintIssueData(id, estimation, completed, completedAt);
    }

    private SprintScopeEvent scopeEvent(int sprintId, int issueId, SprintScopeEventType type, int estimation, String occurredAt) {
        return SprintScopeEvent.builder()
                .sprintId(sprintId)
                .issueId(issueId)
                .type(type)
                .estimation(estimation)
                .occurredAt(time(occurredAt))
                .build();
    }

    private ZonedDateTime time(String value) {
        return ZonedDateTime.parse(value);
    }

    private List<Instant> instants(SprintBurnupDTO dto) {
        return dto.getPoints().stream().map(point -> point.getTimestamp().toInstant()).toList();
    }

    private List<Integer> completedWork(SprintBurnupDTO dto) {
        return dto.getPoints().stream().map(BurnupPointDTO::getCompletedWork).toList();
    }

    private List<Integer> totalScope(SprintBurnupDTO dto) {
        return dto.getPoints().stream().map(BurnupPointDTO::getTotalScope).toList();
    }
}