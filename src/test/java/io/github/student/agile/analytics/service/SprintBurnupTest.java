package io.github.student.agile.analytics.service;

import io.github.student.agile.analytics.dto.BurnupDTO;
import io.github.student.agile.analytics.dto.BurnupPointDTO;
import io.github.student.agile.analytics.exception.AnalyticsNotFoundException;
import io.github.student.agile.core.domain.Issue;
import io.github.student.agile.core.domain.IssueStatus;
import io.github.student.agile.core.domain.Sprint;
import io.github.student.agile.core.domain.dictionary.IssueStatusID;
import io.github.student.agile.core.repository.IssueRepository;
import io.github.student.agile.core.repository.SprintRepository;
import io.github.student.agile.core.repository.ProjectRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import static io.github.student.agile.core.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.core.domain.dictionary.IssueStatusID.IN_PROGRESS;
import static io.github.student.agile.core.domain.dictionary.IssueStatusID.TO_DO;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SprintBurnupTest {

    private final SprintMetricsCalculator calculator =
            new SprintMetricsCalculator();

    private final ZoneId zone = ZoneId.of("Europe/Warsaw");

    private final ZonedDateTime start =
            ZonedDateTime.of(2026, 11, 1, 9, 0, 0, 0, zone);

    private final ZonedDateTime end =
            ZonedDateTime.of(2026, 11, 5, 17, 0, 0, 0, zone);

    private final LocalDate today = LocalDate.of(2026, 11, 5);

    private final Sprint sprint = Sprint.builder()
            .id(1)
            .name("Sprint 1")
            .startDate(start)
            .endDate(end)
            .active(false)
            .isDone(false)
            .build();

    @Test
    void pointsAreInChronologicalOrder() {
        BurnupDTO result = calculator.calculateBurnup(
                sprint, List.of(issue(DONE, 5, 2)), today);

        assertEquals(6, result.points().size());

        for (int i = 0; i < result.points().size(); i++) {
            assertEquals(i, result.points().get(i).day());

            if (i > 0) {
                assertFalse(result.points().get(i).date()
                        .isBefore(result.points().get(i - 1).date()));
            }
        }

        assertEquals(start.toLocalDate(), result.points().get(0).date());
        assertEquals(end.toLocalDate(), result.points().get(5).date());
    }

    @Test
    void completedWorkNeverDecreases() {
        List<Issue> issues = List.of(
                issue(DONE, 3, 1),
                issue(DONE, 5, 3),
                issue(DONE, 7, 5));

        BurnupDTO result = calculator.calculateBurnup(
                sprint, issues, today);

        int previous = 0;

        for (BurnupPointDTO point : result.points()) {
            assertTrue(point.completedWork() >= previous);
            assertTrue(point.completedWork() <= point.totalScope());
            previous = point.completedWork();
        }
    }

    @Test
    void completedWorkIncreasesCorrectly() {
        List<Issue> issues = List.of(
                issue(DONE, 4, 1),
                issue(DONE, 4, 2),
                issue(DONE, 4, 3),
                issue(DONE, 4, 4),
                issue(DONE, 4, 5));

        BurnupDTO result = calculator.calculateBurnup(
                sprint, issues, today);

        assertEquals(
                List.of(0, 4, 8, 12, 16, 20),
                result.points().stream()
                        .map(BurnupPointDTO::completedWork)
                        .toList());

        assertEquals("STORY_POINTS", result.estimationUnit());
        assertFalse(result.scopeHistoryAvailable());

        for (BurnupPointDTO point : result.points()) {
            assertEquals(20, point.totalScope());
        }
    }

    @Test
    void lastPointEqualsSprintVelocity() {
        List<Issue> issues = List.of(
                issue(DONE, 5, 2),
                issue(DONE, 3, 4),
                issue(IN_PROGRESS, 7, null),
                issue(TO_DO, 2, null));

        BurnupDTO result = calculator.calculateBurnup(
                sprint, issues, today);

        BurnupPointDTO last =
                result.points().get(result.points().size() - 1);

        assertEquals(calculator.velocity(sprint, issues),
                last.completedWork());

        assertEquals(8, last.completedWork());
        assertEquals(17, last.totalScope());
    }

    @Test
    void issuesFromOtherSprintsAreIgnored() {
        Sprint otherSprint = Sprint.builder().id(2).build();

        Issue foreignIssue = issue(DONE, 100, 2);
        foreignIssue.setSprint(otherSprint);

        BurnupDTO result = calculator.calculateBurnup(
                sprint,
                List.of(issue(DONE, 5, 2), foreignIssue),
                today);

        BurnupPointDTO last =
                result.points().get(result.points().size() - 1);

        assertEquals(5, last.completedWork());
        assertEquals(5, last.totalScope());
    }

    @Test
    void missingAndNegativeEstimationsCountAsZero() {
        List<Issue> issues = List.of(
                issue(DONE, null, 2),
                issue(DONE, -5, 3),
                issue(TO_DO, null, null),
                issue(IN_PROGRESS, 0, null));

        BurnupDTO result = calculator.calculateBurnup(
                sprint, issues, today);

        assertEquals(6, result.points().size());

        for (BurnupPointDTO point : result.points()) {
            assertEquals(0, point.completedWork());
            assertEquals(0, point.totalScope());
        }
    }

    @Test
    void emptySprintHasZeroWorkAndScope() {
        BurnupDTO result = calculator.calculateBurnup(
                sprint, List.of(), today);

        assertEquals(6, result.points().size());

        for (BurnupPointDTO point : result.points()) {
            assertEquals(0, point.completedWork());
            assertEquals(0, point.totalScope());
        }
    }

    @Test
    void sprintWithoutStartDateReturnsEmptyPoints() {
        Sprint unscheduled = Sprint.builder().id(3).build();

        BurnupDTO result = calculator.calculateBurnup(
                unscheduled, List.of(), today);

        assertTrue(result.points().isEmpty());
        assertNull(result.startDate());
        assertFalse(result.scopeHistoryAvailable());
    }

    @Test
    void completedSprintIncludesIncompleteSnapshot() {
        Sprint completedSprint = Sprint.builder()
                .id(4)
                .startDate(start)
                .endDate(end)
                .active(false)
                .isDone(true)
                .incompleteIssueCount(2)
                .incompleteEstimation(6)
                .build();

        Issue doneIssue = issue(DONE, 4, 3);
        doneIssue.setSprint(completedSprint);

        BurnupDTO result = calculator.calculateBurnup(
                completedSprint, List.of(doneIssue), today);

        for (BurnupPointDTO point : result.points()) {
            assertEquals(10, point.totalScope());
        }

        assertEquals(4, result.points().get(5).completedWork());
    }

    @Test
    void completedSprintClampsCompletionDates() {
        Sprint completedSprint = Sprint.builder()
                .id(5)
                .startDate(start)
                .endDate(end)
                .active(false)
                .isDone(true)
                .incompleteIssueCount(0)
                .incompleteEstimation(0)
                .build();

        Issue early = issue(DONE, 3, 1);
        early.setSprint(completedSprint);
        early.setLastModifiedDate(
                Date.from(start.minusDays(2).toInstant()));

        Issue late = issue(DONE, 7, 10);
        late.setSprint(completedSprint);

        BurnupDTO result = calculator.calculateBurnup(
                completedSprint, List.of(early, late), today);

        assertEquals(0, result.points().get(0).completedWork());
        assertEquals(3, result.points().get(1).completedWork());
        assertEquals(3, result.points().get(4).completedWork());
        assertEquals(10, result.points().get(5).completedWork());
    }

    @Test
    void activeSprintGeneratesPointsUpToToday() {
        Sprint activeSprint = Sprint.builder()
                .id(6)
                .startDate(start)
                .endDate(end)
                .active(true)
                .isDone(false)
                .build();

        Issue done = issue(DONE, 4, 2);
        done.setSprint(activeSprint);

        LocalDate mockToday = LocalDate.of(2026, 11, 3);

        BurnupDTO result = calculator.calculateBurnup(
                activeSprint, List.of(done), mockToday);

        assertEquals(4, result.points().size());
        assertEquals(mockToday, result.endDate());
        assertEquals(4, result.points().get(3).completedWork());
    }

    @Test
    void nonexistentSprintThrowsNotFoundException() {
        SprintRepository sprintRepository =
                mock(SprintRepository.class);

        IssueRepository issueRepository =
                mock(IssueRepository.class);

        ProjectRepository projectRepository =
                mock(ProjectRepository.class);

        when(sprintRepository.findById(999999))
                .thenReturn(Optional.empty());

        SprintAnalyticsService service = new SprintAnalyticsService(
                sprintRepository, issueRepository, projectRepository, calculator);

        assertThrows(AnalyticsNotFoundException.class,
                () -> service.getSprintBurnup(999999));

        verifyNoInteractions(issueRepository, projectRepository);
    }

    private Issue issue(IssueStatusID status,
                        Integer estimation,
                        Integer dayOfMonth) {

        Date modifiedDate = null;

        if (dayOfMonth != null) {
            modifiedDate = Date.from(
                    ZonedDateTime.of(
                            2026, 11, dayOfMonth,
                            12, 0, 0, 0, zone).toInstant());
        }

        Issue issue = Issue.builder()
                .issueStatus(new IssueStatus(status.getStatusID(), null))
                .estimation(estimation)
                .sprint(sprint)
                .build();

        issue.setLastModifiedDate(modifiedDate);
        return issue;
    }
}
