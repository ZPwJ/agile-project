package io.github.student.agile.analytics.service;

import io.github.student.agile.analytics.dto.BurndownPoint;
import io.github.student.agile.analytics.dto.BurnupDTO;
import io.github.student.agile.analytics.dto.BurnupPointDTO;
import io.github.student.agile.analytics.dto.SprintReport;
import io.github.student.agile.analytics.exception.AnalyticsNotFoundException;
import io.github.student.agile.core.domain.Issue;
import io.github.student.agile.core.domain.IssueStatus;
import io.github.student.agile.core.domain.Project;
import io.github.student.agile.core.domain.Sprint;
import io.github.student.agile.core.repository.IssueRepository;
import io.github.student.agile.core.repository.ProjectRepository;
import io.github.student.agile.core.repository.SprintRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static io.github.student.agile.core.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.core.domain.dictionary.IssueStatusID.IN_PROGRESS;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests of {@link SprintAnalyticsService}: report (WF-1, WF-2), burndown (WF-3), burnup (WF-4)
 * and CSV export (WF-7). Repositories are mocked, the real {@link SprintMetricsCalculator} computes the metrics.
 */
@ExtendWith(MockitoExtension.class)
class SprintAnalyticsServiceTest {

    private static final int PROJECT_ID = 10;
    private static final int SPRINT_ID = 7;

    @Mock private SprintRepository sprintRepository;
    @Mock private IssueRepository issueRepository;
    @Mock private ProjectRepository projectRepository;
    @Spy private SprintMetricsCalculator metricsCalculator = new SprintMetricsCalculator();

    @InjectMocks private SprintAnalyticsService analyticsService;

    private Project project;

    @BeforeEach
    void setUp() {
        project = Project.builder().id(PROJECT_ID).name("Project").build();
    }

    @Test
    void reportOfEmptySprintHasZeroMetrics() {
        Sprint sprint = activeSprint();
        givenSprint(sprint, List.of());

        SprintReport report = analyticsService.getSprintReport(SPRINT_ID);

        assertAll(
                () -> assertEquals(SPRINT_ID, report.sprintId()),
                () -> assertEquals("Sprint", report.sprintName()),
                () -> assertEquals(PROJECT_ID, report.projectId()),
                () -> assertNotNull(report.startDate()),
                () -> assertEquals(0, report.totalIssues()),
                () -> assertEquals(0, report.completedIssues()),
                () -> assertEquals(0, report.incompleteIssues()),
                () -> assertEquals(0, report.velocity()),
                () -> assertEquals(0, report.incompleteEstimation()));
    }

    @Test
    void reportOfActiveSprintCountsDoneAndIncompleteIssues() {
        Sprint sprint = activeSprint();
        givenSprint(sprint, activeSprintIssues(sprint));

        SprintReport report = analyticsService.getSprintReport(SPRINT_ID);

        assertAll(
                () -> assertEquals(5, report.totalIssues()),
                () -> assertEquals(2, report.completedIssues()),
                () -> assertEquals(3, report.incompleteIssues()),
                () -> assertEquals(5, report.velocity()),
                () -> assertEquals(8, report.incompleteEstimation()));
    }

    @Test
    void reportOfStoppedSprintAddsIncompleteSnapshot() {
        Sprint sprint = stoppedSprint();
        givenSprint(sprint, List.of(issue(sprint, DONE.getStatusID(), 5), issue(sprint, DONE.getStatusID(), null)));

        SprintReport report = analyticsService.getSprintReport(SPRINT_ID);

        assertAll(
                () -> assertNotNull(report.endDate()),
                () -> assertEquals(5, report.totalIssues()),
                () -> assertEquals(2, report.completedIssues()),
                () -> assertEquals(3, report.incompleteIssues()),
                () -> assertEquals(5, report.velocity()),
                () -> assertEquals(8, report.incompleteEstimation()));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {0, -1})
    void invalidSprintIdIsRejected(Integer sprintId) {
        assertThrows(IllegalArgumentException.class, () -> analyticsService.getSprintReport(sprintId));
        assertThrows(IllegalArgumentException.class, () -> analyticsService.getSprintBurndown(sprintId));
        assertThrows(IllegalArgumentException.class, () -> analyticsService.getSprintBurnup(sprintId));
        verifyNoInteractions(sprintRepository);
    }

    @Test
    void missingSprintThrowsNotFound() {
        when(sprintRepository.findById(999999)).thenReturn(Optional.empty());

        AnalyticsNotFoundException report = assertThrows(AnalyticsNotFoundException.class,
                () -> analyticsService.getSprintReport(999999));
        AnalyticsNotFoundException burndown = assertThrows(AnalyticsNotFoundException.class,
                () -> analyticsService.getSprintBurndown(999999));
        AnalyticsNotFoundException burnup = assertThrows(AnalyticsNotFoundException.class,
                () -> analyticsService.getSprintBurnup(999999));

        assertEquals("Sprint not found: 999999", report.getMessage());
        assertEquals("Sprint not found: 999999", burndown.getMessage());
        assertEquals("Sprint not found: 999999", burnup.getMessage());
    }

    @Test
    void completedSprintWithoutSnapshotIsRejected() {
        Sprint sprint = stoppedSprint();
        sprint.setIncompleteIssueCount(null);
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(sprint));

        assertThrows(IllegalStateException.class, () -> analyticsService.getSprintReport(SPRINT_ID));
    }

    @Test
    void burndownOfEmptySprintHasNoRemainingWork() {
        Sprint sprint = activeSprint();
        givenSprint(sprint, List.of());

        List<BurndownPoint> points = analyticsService.getSprintBurndown(SPRINT_ID);

        assertFalse(points.isEmpty());
        assertNotNull(points.getFirst().date());
        assertEquals(0, points.getFirst().remainingWork());
        assertEquals("STORY_POINTS", points.getFirst().unit());
    }

    @Test
    void burndownSubtractsDoneWork() {
        Sprint sprint = activeSprint();
        givenSprint(sprint, List.of(
                issue(sprint, DONE.getStatusID(), 5),
                issue(sprint, DONE.getStatusID(), 3),
                issue(sprint, IN_PROGRESS.getStatusID(), 8)));

        List<BurndownPoint> points = analyticsService.getSprintBurndown(SPRINT_ID);

        assertEquals(8, points.getLast().remainingWork());
    }

    @Test
    void burndownOfStoppedSprintKeepsIncompleteSnapshot() {
        Sprint sprint = stoppedSprint();
        givenSprint(sprint, List.of(issue(sprint, DONE.getStatusID(), 5)));

        List<BurndownPoint> points = analyticsService.getSprintBurndown(SPRINT_ID);

        assertEquals(8, points.getLast().remainingWork());
    }

    @Test
    void burnupOfEmptySprintHasZeroScopeAndWork() {
        Sprint sprint = activeSprint();
        givenSprint(sprint, List.of());

        BurnupDTO burnup = analyticsService.getSprintBurnup(SPRINT_ID);

        assertAll(
                () -> assertEquals(SPRINT_ID, burnup.sprintId()),
                () -> assertEquals("STORY_POINTS", burnup.estimationUnit()),
                () -> assertNotNull(burnup.startDate()),
                () -> assertNotNull(burnup.endDate()),
                () -> assertFalse(burnup.scopeHistoryAvailable()),
                () -> assertEquals(0, burnup.points().getFirst().day()),
                () -> assertTrue(burnup.points().stream()
                        .allMatch(point -> point.completedWork() == 0 && point.totalScope() == 0)));
    }

    @Test
    void burnupTracksCompletedWorkOfActiveSprint() {
        Sprint sprint = activeSprint();
        givenSprint(sprint, List.of(
                issue(sprint, DONE.getStatusID(), 5),
                issue(sprint, DONE.getStatusID(), 3),
                issue(sprint, IN_PROGRESS.getStatusID(), 8)));

        List<BurnupPointDTO> points = analyticsService.getSprintBurnup(SPRINT_ID).points();

        assertEquals(0, points.getFirst().completedWork());
        assertTrue(points.stream().allMatch(point -> point.totalScope() == 16));
        assertEquals(8, points.getLast().completedWork());
    }

    @Test
    void burnupOfStoppedSprintIncludesIncompleteSnapshotInScope() {
        Sprint sprint = stoppedSprint();
        givenSprint(sprint, List.of(issue(sprint, DONE.getStatusID(), 5)));

        BurnupDTO burnup = analyticsService.getSprintBurnup(SPRINT_ID);

        assertNotNull(burnup.endDate());
        assertTrue(burnup.points().stream().allMatch(point -> point.totalScope() == 13));
        assertEquals(5, burnup.points().getLast().completedWork());
    }

    @Test
    void burnupOfSprintWithoutStartDateHasNoPoints() {
        Sprint sprint = activeSprint();
        sprint.setActive(false);
        sprint.setStartDate(null);
        givenSprint(sprint, List.of());

        BurnupDTO burnup = analyticsService.getSprintBurnup(SPRINT_ID);

        assertEquals(SPRINT_ID, burnup.sprintId());
        assertTrue(burnup.points().isEmpty());
    }

    @Test
    void csvExportContainsFilteredSprints() {
        ZonedDateTime january = ZonedDateTime.of(2024, 1, 15, 0, 0, 0, 0, ZoneOffset.UTC);
        Sprint janSprint = Sprint.builder().id(1).name("January sprint").startDate(january)
                .active(false).isDone(false).project(project).build();
        Sprint febSprint = Sprint.builder().id(2).name("February sprint").startDate(january.plusMonths(1))
                .active(false).isDone(false).project(project).build();
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(sprintRepository.findAllByProject(project)).thenReturn(List.of(febSprint, janSprint));
        when(issueRepository.findAllBySprintIn(anyCollection()))
                .thenReturn(List.of(issue(janSprint, DONE.getStatusID(), 4)));

        String csv = analyticsService.exportSprintsCsv(PROJECT_ID,
                LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 31));

        assertEquals("projectId,sprintId,sprintName,startDate,endDate,"
                        + "completedIssueCount,incompleteIssueCount,velocity\r\n"
                        + "10,1,January sprint,2024-01-15T00:00:00Z,,1,0,4\r\n",
                csv);
    }

    private void givenSprint(Sprint sprint, List<Issue> issues) {
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(sprint));
        when(issueRepository.findAllBySprint(sprint)).thenReturn(issues);
    }

    private Sprint activeSprint() {
        return Sprint.builder()
                .id(SPRINT_ID)
                .name("Sprint")
                .startDate(ZonedDateTime.now(ZoneOffset.UTC))
                .active(true)
                .isDone(false)
                .project(project)
                .build();
    }

    /**
     * Sprint after stopSprint: incomplete issues went back to the backlog,
     * the sprint keeps their count (3) and estimation (8) as a snapshot.
     */
    private Sprint stoppedSprint() {
        Sprint sprint = activeSprint();
        sprint.setActive(false);
        sprint.setIsDone(true);
        sprint.setEndDate(sprint.getStartDate());
        sprint.setIncompleteIssueCount(3);
        sprint.setIncompleteEstimation(8);
        return sprint;
    }

    /** Two DONE issues (5 SP and no estimation), two in progress (8 SP and none), one without status. */
    private static List<Issue> activeSprintIssues(Sprint sprint) {
        List<Issue> issues = new ArrayList<>();
        issues.add(issue(sprint, DONE.getStatusID(), 5));
        issues.add(issue(sprint, DONE.getStatusID(), null));
        issues.add(issue(sprint, IN_PROGRESS.getStatusID(), 8));
        issues.add(issue(sprint, IN_PROGRESS.getStatusID(), null));
        issues.add(Issue.builder().sprint(sprint).build());
        return issues;
    }

    private static Issue issue(Sprint sprint, Integer statusId, Integer estimation) {
        return Issue.builder()
                .sprint(sprint)
                .estimation(estimation)
                .issueStatus(new IssueStatus(statusId, null))
                .build();
    }
}
