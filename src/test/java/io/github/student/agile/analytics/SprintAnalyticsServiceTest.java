package io.github.student.agile.analytics;

import io.github.student.agile.common.exception.BusinessRuleException;
import io.github.student.agile.common.exception.ResourceNotFoundException;
import io.github.student.agile.dictionary.IssueStatus;
import io.github.student.agile.dictionary.IssueStatusID;
import io.github.student.agile.issue.Estimation;
import io.github.student.agile.issue.EstimationUnit;
import io.github.student.agile.issue.Issue;
import io.github.student.agile.issue.IssueRepository;
import io.github.student.agile.project.Project;
import io.github.student.agile.project.ProjectRepository;
import io.github.student.agile.sprint.Sprint;
import io.github.student.agile.sprint.SprintRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

import static io.github.student.agile.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.dictionary.IssueStatusID.TO_DO;
import static io.github.student.agile.issue.EstimationUnit.HOURS;
import static io.github.student.agile.issue.EstimationUnit.STORY_POINTS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * Metric calculations on an in-memory issue history. Reading that history from Envers is covered by
 * {@link SprintAnalyticsHistoryIntegrationTest}.
 */
@ExtendWith(MockitoExtension.class)
class SprintAnalyticsServiceTest {

    private static final int PROJECT_ID = 3;
    private static final int SPRINT_ID = 7;
    private static final ZonedDateTime BEFORE_START = ZonedDateTime.parse("2026-11-30T12:00:00Z");
    private static final ZonedDateTime START = ZonedDateTime.parse("2026-12-01T09:00:00Z");
    private static final ZonedDateTime END = ZonedDateTime.parse("2026-12-04T17:00:00Z");
    private static final ZonedDateTime CLOSED_AT = ZonedDateTime.parse("2026-12-04T16:00:00Z");

    @Mock
    private SprintRepository sprintRepository;
    @Mock
    private IssueRepository issueRepository;
    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private SprintHistoryReader historyReader;

    @InjectMocks
    private SprintAnalyticsServiceImpl service;

    private Project project;

    @BeforeEach
    void setUp() {
        project = Project.builder().id(PROJECT_ID).name("Agile").build();
    }

    // Issues 1 (3 SP) and 2 (5 SP) start in the sprint, 2 is done on day 2, issue 3 (2 SP) is added on day 3.
    private static List<IssueSnapshot> scopeChangeHistory() {
        return List.of(
                snap(1, SPRINT_ID, TO_DO, sp(3), BEFORE_START),
                snap(2, SPRINT_ID, TO_DO, sp(5), BEFORE_START),
                snap(2, SPRINT_ID, DONE, sp(5), ZonedDateTime.parse("2026-12-02T10:00:00Z")),
                snap(3, SPRINT_ID, TO_DO, sp(2), ZonedDateTime.parse("2026-12-03T10:00:00Z")));
    }

    // --- report ---

    @Test
    void report_fromHistory_countsScopeChangeButNotInInitialIssuesTest() {
        stubClosedSprint(scopeChangeHistory());

        SprintReportDTO report = service.getSprintReport(SPRINT_ID);

        assertEquals(2, report.getInitialIssueCount());
        assertEquals(1, report.getDoneCount());
        assertEquals(2, report.getNotDoneCount());
        assertEquals(5, report.getVelocity());
        assertEquals(5, report.getRemainingEstimation());
        assertEquals(STORY_POINTS, report.getUnit());
        assertEquals(PROJECT_ID, report.getProjectId());
    }

    @Test
    void report_issueMovedToBacklogOnCloseCountsAsNotDoneTest() {
        stubClosedSprint(List.of(
                snap(1, SPRINT_ID, TO_DO, sp(4), BEFORE_START),
                snap(1, null, TO_DO, sp(4), CLOSED_AT)));

        SprintReportDTO report = service.getSprintReport(SPRINT_ID);

        assertEquals(0, report.getDoneCount());
        assertEquals(1, report.getNotDoneCount());
        assertEquals(4, report.getRemainingEstimation());
    }

    @Test
    void report_issueRemovedBeforeCloseIsNotCountedTest() {
        stubClosedSprint(List.of(
                snap(1, SPRINT_ID, TO_DO, sp(4), BEFORE_START),
                snap(2, SPRINT_ID, TO_DO, sp(1), BEFORE_START),
                snap(2, null, TO_DO, sp(1), ZonedDateTime.parse("2026-12-02T10:00:00Z"))));

        SprintReportDTO report = service.getSprintReport(SPRINT_ID);

        assertEquals(2, report.getInitialIssueCount());
        assertEquals(1, report.getNotDoneCount());
        assertEquals(4, report.getRemainingEstimation());
    }

    @Test
    void report_estimationChangedAfterCloseIsIgnoredTest() {
        stubClosedSprint(List.of(
                snap(1, SPRINT_ID, DONE, sp(3), BEFORE_START),
                snap(1, SPRINT_ID, DONE, sp(13), CLOSED_AT.plusDays(1))));

        assertEquals(3, service.getSprintReport(SPRINT_ID).getVelocity());
    }

    @Test
    void report_withoutHistory_usesCurrentIssuesAndCountsMissingEstimationAsZeroTest() {
        Sprint sprint = closedSprint();
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(sprint));
        when(issueRepository.findAllBySprint(sprint)).thenReturn(List.of(
                issue(DONE, Estimation.of(8, HOURS)), issue(TO_DO, null), issue(TO_DO, Estimation.of(2, HOURS))));

        SprintReportDTO report = service.getSprintReport(SPRINT_ID);

        assertEquals(3, report.getInitialIssueCount());
        assertEquals(8, report.getVelocity());
        assertEquals(2, report.getRemainingEstimation());
        assertEquals(HOURS, report.getUnit());
    }

    @Test
    void report_throwsResourceNotFoundForUnknownSprintTest() {
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.getSprintReport(SPRINT_ID));
    }

    // --- burndown and burnup ---

    @Test
    void burndown_followsScopeChangesDayByDayTest() {
        stubClosedSprint(scopeChangeHistory());

        BurndownDTO burndown = service.getSprintBurndown(SPRINT_ID);

        assertEquals(List.of(8, 3, 5, 5), burndown.getPoints().stream().map(BurndownPointDTO::getRemaining).toList());
        assertEquals(LocalDate.of(2026, 12, 1), burndown.getPoints().get(0).getDate());
        assertEquals("STORY_POINTS", burndown.getUnit());
    }

    @Test
    void burnup_completedPlusRemainingEqualsScopeTest() {
        stubClosedSprint(scopeChangeHistory());

        BurnupDTO burnup = service.getSprintBurnup(SPRINT_ID);

        assertEquals(List.of(0, 5, 5, 5), burnup.getPoints().stream().map(BurnupPointDTO::getCompleted).toList());
        assertEquals(List.of(8, 8, 10, 10), burnup.getPoints().stream().map(BurnupPointDTO::getTotalScope).toList());
    }

    @Test
    void burndownAndBurnup_areEmptyForSprintThatHasNotStartedTest() {
        Sprint notStarted = closedSprint();
        notStarted.setStartDate(null);
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(notStarted));

        assertTrue(service.getSprintBurndown(SPRINT_ID).getPoints().isEmpty());
        assertTrue(service.getSprintBurnup(SPRINT_ID).getPoints().isEmpty());
    }

    @Test
    void burndown_withoutHistory_isFlatLineTest() {
        Sprint sprint = closedSprint();
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(sprint));
        when(issueRepository.findAllBySprint(sprint)).thenReturn(List.of(issue(TO_DO, sp(4)), issue(TO_DO, sp(1))));

        BurndownDTO burndown = service.getSprintBurndown(SPRINT_ID);

        assertEquals(List.of(5, 5, 5, 5), burndown.getPoints().stream().map(BurndownPointDTO::getRemaining).toList());
    }

    @Test
    void burnup_withoutHistory_hasFlatCompletedAndUnknownScopeTest() {
        Sprint sprint = closedSprint();
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(sprint));
        when(issueRepository.findAllBySprint(sprint)).thenReturn(List.of(issue(DONE, sp(4)), issue(TO_DO, sp(1))));

        BurnupDTO burnup = service.getSprintBurnup(SPRINT_ID);

        assertTrue(burnup.getPoints().stream().allMatch(p -> p.getCompleted() == 4));
        assertTrue(burnup.getPoints().stream().allMatch(p -> p.getTotalScope() == null));
    }

    @Test
    void burndown_reportsUnitOfSummedEstimationsTest() {
        stubClosedSprint(List.of(snap(1, SPRINT_ID, TO_DO, Estimation.of(6, HOURS), BEFORE_START)));

        assertEquals("HOURS", service.getSprintBurndown(SPRINT_ID).getUnit());
    }

    @Test
    void burndown_throwsResourceNotFoundForUnknownSprintTest() {
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.getSprintBurndown(SPRINT_ID));
        assertThrows(ResourceNotFoundException.class, () -> service.getSprintBurnup(SPRINT_ID));
    }

    // --- comparison ---

    @Test
    void compare_sortsByStartDateAndAggregatesVelocityTest() {
        Sprint december = sprint(1, ZonedDateTime.parse("2026-12-01T09:00:00Z"), ZonedDateTime.parse("2026-12-04T16:00:00Z"));
        Sprint november = sprint(2, ZonedDateTime.parse("2026-11-15T09:00:00Z"), ZonedDateTime.parse("2026-11-20T16:00:00Z"));
        Sprint notStarted = sprint(3, null, null);
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(sprintRepository.findAllByProjectId(PROJECT_ID)).thenReturn(List.of(december, notStarted, november));
        when(issueRepository.findAllBySprint(december)).thenReturn(List.of(issue(DONE, sp(5)), issue(TO_DO, sp(3))));
        when(issueRepository.findAllBySprint(november)).thenReturn(List.of(issue(DONE, sp(8))));
        when(issueRepository.findAllBySprint(notStarted)).thenReturn(List.of());

        SprintComparisonDTO comparison = service.compareProjectSprints(PROJECT_ID, null, null);

        assertEquals(List.of(2, 1, 3), comparison.getSprints().stream().map(SprintComparisonItemDTO::getSprintId).toList());
        assertEquals(13, comparison.getTotalVelocity());
        assertEquals(4.33, comparison.getAverageVelocity());
        assertEquals(50.0, comparison.getSprints().get(1).getCompletionRate());
        assertEquals(0.0, comparison.getSprints().get(2).getCompletionRate());
    }

    @Test
    void compare_dateFilterKeepsOverlappingSprintsOnlyTest() {
        Sprint december = sprint(1, ZonedDateTime.parse("2026-12-01T09:00:00Z"), ZonedDateTime.parse("2026-12-04T16:00:00Z"));
        Sprint november = sprint(2, ZonedDateTime.parse("2026-11-15T09:00:00Z"), ZonedDateTime.parse("2026-11-20T16:00:00Z"));
        Sprint notStarted = sprint(3, null, null);
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(sprintRepository.findAllByProjectId(PROJECT_ID)).thenReturn(List.of(december, notStarted, november));
        when(issueRepository.findAllBySprint(december)).thenReturn(List.of());

        SprintComparisonDTO comparison = service.compareProjectSprints(PROJECT_ID, LocalDate.of(2026, 12, 3), null);

        assertEquals(List.of(1), comparison.getSprints().stream().map(SprintComparisonItemDTO::getSprintId).toList());
        assertEquals(0.0, comparison.getAverageVelocity());
    }

    @Test
    void compare_emptyProjectHasZeroAverageTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(sprintRepository.findAllByProjectId(PROJECT_ID)).thenReturn(List.of());

        SprintComparisonDTO comparison = service.compareProjectSprints(PROJECT_ID, null, null);

        assertEquals(0, comparison.getSprintCount());
        assertEquals(0.0, comparison.getAverageVelocity());
    }

    @Test
    void compare_rejectsFromAfterToTest() {
        assertThrows(BusinessRuleException.class,
                () -> service.compareProjectSprints(PROJECT_ID, LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 1)));
    }

    @Test
    void compare_throwsResourceNotFoundForUnknownProjectTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.compareProjectSprints(PROJECT_ID, null, null));
    }

    // --- CSV ---

    @Test
    void reportCsv_escapesNameAndFormatsDatesTest() {
        Sprint sprint = closedSprint();
        sprint.setName("Sprint, \"one\"");
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(sprint));
        when(issueRepository.findAllBySprint(sprint)).thenReturn(List.of(issue(DONE, sp(5))));

        String[] lines = service.exportSprintReportCsv(SPRINT_ID).split("\n");

        assertEquals("sprintId,sprintName,projectId,startDate,endDate,initialIssueCount,doneCount,notDoneCount,velocity,remainingEstimation,estimationUnit", lines[0]);
        assertEquals("7,\"Sprint, \"\"one\"\"\",3,2026-12-01T09:00:00Z,2026-12-04T17:00:00Z,1,1,0,5,0,STORY_POINTS", lines[1]);
    }

    @Test
    void comparisonCsv_hasOneRowPerSprintTest() {
        Sprint november = sprint(2, ZonedDateTime.parse("2026-11-15T09:00:00Z"), ZonedDateTime.parse("2026-11-20T16:00:00Z"));
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(sprintRepository.findAllByProjectId(PROJECT_ID)).thenReturn(List.of(november));
        when(issueRepository.findAllBySprint(november)).thenReturn(List.of(issue(DONE, sp(8))));

        String[] lines = service.exportProjectSprintsComparisonCsv(PROJECT_ID, null, null).split("\n");

        assertEquals(2, lines.length);
        assertTrue(lines[0].endsWith("velocity,remainingEstimation,estimationUnit,completionRate"));
        assertTrue(lines[1].endsWith(",8,0,STORY_POINTS,100.00"));
    }

    @Test
    void comparisonCsv_emptyResultHasHeaderOnlyTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(sprintRepository.findAllByProjectId(PROJECT_ID)).thenReturn(List.of());

        assertEquals(1, service.exportProjectSprintsComparisonCsv(PROJECT_ID, null, null).split("\n").length);
    }

    // --- helpers ---

    private void stubClosedSprint(List<IssueSnapshot> history) {
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(closedSprint()));
        when(historyReader.load(SPRINT_ID)).thenReturn(history);
    }

    private Sprint closedSprint() {
        Sprint sprint = sprint(SPRINT_ID, START, CLOSED_AT);
        sprint.setEndDate(END);
        return sprint;
    }

    private Sprint sprint(int id, ZonedDateTime start, ZonedDateTime closedAt) {
        return Sprint.builder().id(id).name("Sprint " + id).project(project).startDate(start).closedAt(closedAt)
                .active(false).isDone(closedAt != null).build();
    }

    private static IssueSnapshot snap(int issueId, Integer sprintId, IssueStatusID status, Estimation estimation, ZonedDateTime at) {
        return new IssueSnapshot(issueId, sprintId, status.getStatusID(), estimation, at);
    }

    private static Issue issue(IssueStatusID statusID, Estimation estimation) {
        IssueStatus status = new IssueStatus();
        status.setId(statusID.getStatusID());
        return Issue.builder().issueStatus(status).estimation(estimation).build();
    }

    private static Estimation sp(int value) {
        return Estimation.of(value, STORY_POINTS);
    }
}
