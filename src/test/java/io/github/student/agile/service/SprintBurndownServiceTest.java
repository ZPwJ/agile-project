package io.github.student.agile.service;

import io.github.student.agile.exception.definition.SprintNotStartedException;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintScopeEvent;
import io.github.student.agile.resource.domain.dictionary.SprintScopeEventType;
import io.github.student.agile.resource.dto.BurndownPointDTO;
import io.github.student.agile.resource.dto.BurndownPointType;
import io.github.student.agile.resource.dto.SprintBurndownDTO;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.service.SprintAnalyticsData;
import io.github.student.agile.resource.service.SprintAnalyticsDataProvider;
import io.github.student.agile.resource.service.SprintBurndownServiceImpl;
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

import static io.github.student.agile.resource.domain.dictionary.SprintScopeEventType.START;
import static io.github.student.agile.resource.dto.BurndownPointType.CURRENT;
import static io.github.student.agile.resource.dto.BurndownPointType.END_OF_DAY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SprintBurndownServiceTest {

    private static final int SPRINT_ID = 20;
    private static final String SPRINT_START = "2026-12-01T09:00:00Z";
    private static final Instant NOW = Instant.parse("2026-12-03T12:00:00Z");

    @Mock
    private SprintAnalyticsDataProvider sprintAnalyticsDataProvider;

    @Mock
    private IssueRepository issueRepository;

    private SprintBurndownServiceImpl sprintBurndownService;

    private Sprint sprint;

    @BeforeEach
    void setUp() {
        sprintBurndownService = new SprintBurndownServiceImpl(
                sprintAnalyticsDataProvider,
                issueRepository,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );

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
    void returnsSprintDataAndEstimationUnit() {
        SprintBurndownDTO result = burndown(
                List.of(issue(1, 5, false, null)),
                List.of(scopeEvent(1, START, 5, SPRINT_START)));

        assertEquals(SPRINT_ID, result.getSprintId());
        assertEquals("Sprint 1", result.getSprintName());
        assertEquals(10, result.getProjectId());
        assertEquals(time(SPRINT_START), result.getStartDate());
        assertEquals("STORY_POINTS", result.getEstimationUnit());
        assertTrue(result.getHistoryComplete());
    }

    @Test
    void returnsPointsFromSprintStartThroughEndOfEachDayToNow() {
        SprintBurndownDTO result = burndown(
                List.of(issue(1, 5, false, null)),
                List.of(scopeEvent(1, START, 5, SPRINT_START)));

        assertEquals(List.of(
                Instant.parse("2026-12-01T09:00:00Z"),
                Instant.parse("2026-12-02T00:00:00Z"),
                Instant.parse("2026-12-03T00:00:00Z"),
                Instant.parse("2026-12-03T12:00:00Z")
        ), instants(result));
        assertEquals(List.of(BurndownPointType.START, END_OF_DAY, END_OF_DAY, CURRENT), types(result));
    }

    @Test
    void decreasesRemainingWorkWhenIssuesAreCompleted() {
        SprintBurndownDTO result = burndown(
                List.of(
                        issue(1, 5, true, time("2026-12-01T15:00:00Z")),
                        issue(2, 3, true, time("2026-12-02T10:00:00Z")),
                        issue(3, 2, false, null)),
                List.of(
                        scopeEvent(1, START, 5, SPRINT_START),
                        scopeEvent(2, START, 3, SPRINT_START),
                        scopeEvent(3, START, 2, SPRINT_START)));

        assertEquals(List.of(10, 5, 2, 2), remainingWork(result));
    }

    @Test
    void finishedSprintEndsWithEndOfDayPointAtSprintEndDate() {
        sprint.setActive(false);
        sprint.setIsDone(true);
        sprint.setEndDate(time("2026-12-02T16:00:00Z"));

        SprintBurndownDTO result = burndown(
                List.of(
                        issue(1, 5, true, time("2026-12-02T10:00:00Z")),
                        issue(2, 3, false, null)),
                List.of(
                        scopeEvent(1, START, 5, SPRINT_START),
                        scopeEvent(2, START, 3, SPRINT_START)));

        assertEquals(List.of(
                Instant.parse("2026-12-01T09:00:00Z"),
                Instant.parse("2026-12-02T00:00:00Z"),
                Instant.parse("2026-12-02T16:00:00Z")
        ), instants(result));
        assertEquals(List.of(BurndownPointType.START, END_OF_DAY, END_OF_DAY), types(result));
        assertEquals(List.of(8, 8, 3), remainingWork(result));
    }

    @Test
    void returnsOnlyStartAndLastPointWhenSprintHasNoScopeHistory() {
        SprintBurndownDTO result = burndown(
                List.of(
                        issue(1, 5, true, time("2026-12-02T10:00:00Z")),
                        issue(2, 2, false, null)),
                List.of());

        assertFalse(result.getHistoryComplete());
        assertEquals(List.of(
                Instant.parse("2026-12-01T09:00:00Z"),
                Instant.parse("2026-12-03T12:00:00Z")
        ), instants(result));
        assertEquals(List.of(7, 2), remainingWork(result));
    }

    @Test
    void throwsSprintNotStartedWhenSprintWasNotStarted() {
        sprint.setActive(false);
        when(sprintAnalyticsDataProvider.getSprintAnalyticsData(SPRINT_ID))
                .thenReturn(new SprintAnalyticsData(sprint, List.of(), List.of()));

        assertThrows(SprintNotStartedException.class, () -> sprintBurndownService.getSprintBurndown(SPRINT_ID));
    }

    private SprintBurndownDTO burndown(List<SprintIssueData> issues, List<SprintScopeEvent> scopeEvents) {
        when(sprintAnalyticsDataProvider.getSprintAnalyticsData(SPRINT_ID))
                .thenReturn(new SprintAnalyticsData(sprint, issues, scopeEvents));
        return sprintBurndownService.getSprintBurndown(SPRINT_ID);
    }

    private SprintIssueData issue(int issueId, int estimation, boolean completed, ZonedDateTime completedAt) {
        return new SprintIssueData(issueId, estimation, completed, completedAt);
    }

    private SprintScopeEvent scopeEvent(int issueId, SprintScopeEventType type, int estimation, String occurredAt) {
        return SprintScopeEvent.builder()
                .sprintId(SPRINT_ID)
                .issueId(issueId)
                .type(type)
                .estimation(estimation)
                .occurredAt(time(occurredAt))
                .build();
    }

    private ZonedDateTime time(String value) {
        return ZonedDateTime.parse(value);
    }

    private List<Instant> instants(SprintBurndownDTO result) {
        return result.getPoints().stream()
                .map(point -> point.getDate().toInstant())
                .toList();
    }

    private List<BurndownPointType> types(SprintBurndownDTO result) {
        return result.getPoints().stream()
                .map(BurndownPointDTO::getType)
                .toList();
    }

    private List<Integer> remainingWork(SprintBurndownDTO result) {
        return result.getPoints().stream()
                .map(BurndownPointDTO::getRemainingWork)
                .toList();
    }
}
