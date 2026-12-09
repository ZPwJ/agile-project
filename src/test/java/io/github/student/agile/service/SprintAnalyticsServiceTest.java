package io.github.student.agile.service;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.exception.definition.BusinessRuleException;
import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueHistory;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.BurndownDTO;
import io.github.student.agile.resource.dto.BurnupDTO;
import io.github.student.agile.resource.dto.SprintComparisonDTO;
import io.github.student.agile.resource.dto.SprintReportDTO;
import io.github.student.agile.resource.repository.IssueHistoryRepository;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.dto.request.IssueMRO;
import io.github.student.agile.resource.service.IssueHistoryService;
import io.github.student.agile.resource.service.IssueService;
import io.github.student.agile.resource.service.SprintAnalyticsService;
import io.github.student.agile.resource.service.SprintService;
import io.github.student.agile.resource.service.UserService;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import static io.github.student.agile.builder.IssueBuilder.createDefaultIssue;
import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithSprint;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.CODE_REVIEW;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_PROGRESS;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_TESTS;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.TO_DO;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(classes = TestConfiguration.class)
@Transactional
class SprintAnalyticsServiceTest {

    @Autowired
    private SprintAnalyticsService sprintAnalyticsService;
    @Autowired
    private IssueHistoryService issueHistoryService;
    @Autowired
    private IssueService issueService;
    @Autowired
    private SprintService sprintService;
    @Autowired
    private SprintRepository sprintRepository;
    @Autowired
    private ProjectRepository projectRepository;
    @Autowired
    private IssueRepository issueRepository;
    @Autowired
    private IssueStatusRepository issueStatusRepository;
    @Autowired
    private IssueHistoryRepository issueHistoryRepository;
    @MockBean
    private UserService userService;

    private Sprint sprint;

    @BeforeEach
    void setUp() {
        Mockito.when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
        Project project = projectRepository.save(createProjectEntity());
        sprint = sprintRepository.save(createSprintEntity(project, Boolean.TRUE));
    }

    private Issue issue(Integer statusId, Integer estimation) {
        Issue issue = createIssueEntityWithSprint(sprint);
        issue.setIssueStatus(issueStatusRepository.findById(statusId).orElseThrow());
        issue.setEstimation(estimation);
        return issueRepository.save(issue);
    }

    @Test
    void emptySprint_allZeros() {
        SprintReportDTO r = sprintAnalyticsService.getSprintReport(sprint.getId());
        assertEquals(0, r.getDoneCount());
        assertEquals(0, r.getNotDoneCount());
        assertEquals(0, r.getVelocity());
        assertEquals(0, r.getRemainingEstimation());
    }

    @Test
    void onlyUnfinished_velocityZero() {
        issue(TO_DO.getStatusID(), 3);
        issue(TO_DO.getStatusID(), 5);

        SprintReportDTO r = sprintAnalyticsService.getSprintReport(sprint.getId());
        assertEquals(0, r.getVelocity());
        assertEquals(2, r.getNotDoneCount());
        assertEquals(8, r.getRemainingEstimation());
    }

    @Test
    void doneWithoutEstimation_countsAsZeroPoints() {
        issue(DONE.getStatusID(), null);

        SprintReportDTO r = sprintAnalyticsService.getSprintReport(sprint.getId());
        assertEquals(1, r.getDoneCount());
        assertEquals(0, r.getVelocity());
    }

    @Test
    void mixed_sumsAreCorrect() {
        issue(DONE.getStatusID(), 5);
        issue(DONE.getStatusID(), 3);
        issue(TO_DO.getStatusID(), 2);

        SprintReportDTO r = sprintAnalyticsService.getSprintReport(sprint.getId());
        assertEquals(2, r.getDoneCount());
        assertEquals(1, r.getNotDoneCount());
        assertEquals(8, r.getVelocity());
        assertEquals(2, r.getRemainingEstimation());
        assertEquals(3, r.getInitialIssueCount());
    }

    @Test
    void closedSprint_unfinishedIssueStillCountedFromHistory() {
        Issue unfinished = issue(TO_DO.getStatusID(), 4);
        issueHistoryService.recordSnapshot(unfinished);   // był w sprincie
        unfinished.setSprint(null);                        // stopSprint odpiął go
        issueRepository.save(unfinished);

        SprintReportDTO r = sprintAnalyticsService.getSprintReport(sprint.getId());
        assertEquals(1, r.getNotDoneCount());
        assertEquals(4, r.getRemainingEstimation());
    }

    // --- history-based report: data built through services, so every change is recorded ---

    @Test
    void closedSprint_reportUsesHistoryAtStartAndClose() {
        Project project = newProject();
        Integer done = newIssue(project, 5);
        Integer unfinished = newIssue(project, 3);
        Sprint sprint = startedSprint(project, done, unfinished);

        Integer removedMidSprint = newIssue(project, 8);
        sprintService.addIssueToSprint(removedMidSprint, sprint.getId());
        sprintService.deleteIssueFromSprint(sprint.getId(), removedMidSprint);
        markDone(done);
        sprintService.stopSprint(project.getId());

        IssueMRO reestimated = createDefaultIssue(project.getId());
        reestimated.setIssueID(done);
        reestimated.setEstimation(13);
        issueService.updateIssue(reestimated);   // after close: must not change the report

        SprintReportDTO r = sprintAnalyticsService.getSprintReport(sprint.getId());
        assertEquals(2, r.getInitialIssueCount());
        assertEquals(1, r.getDoneCount());
        assertEquals(1, r.getNotDoneCount());   // unfinished one is back in backlog; removed one is not counted
        assertEquals(5, r.getVelocity());
        assertEquals(3, r.getRemainingEstimation());
    }

    @Test
    void closedSprint_onlyUnfinished_velocityZero() {
        Project project = newProject();
        Sprint sprint = startedSprint(project, newIssue(project, 3), newIssue(project, 5));
        sprintService.stopSprint(project.getId());

        SprintReportDTO r = sprintAnalyticsService.getSprintReport(sprint.getId());
        assertEquals(2, r.getInitialIssueCount());
        assertEquals(0, r.getDoneCount());
        assertEquals(2, r.getNotDoneCount());
        assertEquals(0, r.getVelocity());
        assertEquals(8, r.getRemainingEstimation());
    }

    @Test
    void closedSprint_doneWithoutEstimation_countsAsZeroPoints() {
        Project project = newProject();
        Integer withoutEstimation = newIssue(project, null);
        Sprint sprint = startedSprint(project, withoutEstimation);
        markDone(withoutEstimation);
        sprintService.stopSprint(project.getId());

        SprintReportDTO r = sprintAnalyticsService.getSprintReport(sprint.getId());
        assertEquals(1, r.getDoneCount());
        assertEquals(0, r.getVelocity());
    }

    @Test
    void issueAddedAfterStart_notInitialButCounted() {
        Project project = newProject();
        Sprint sprint = startedSprint(project, newIssue(project, 2));
        sprintService.addIssueToSprint(newIssue(project, 4), sprint.getId());
        sprintService.stopSprint(project.getId());

        SprintReportDTO r = sprintAnalyticsService.getSprintReport(sprint.getId());
        assertEquals(1, r.getInitialIssueCount());
        assertEquals(2, r.getNotDoneCount());
        assertEquals(6, r.getRemainingEstimation());
    }

    @Test
    void activeSprint_reportsCurrentState() {
        Project project = newProject();
        Integer done = newIssue(project, 5);
        Sprint sprint = startedSprint(project, done, newIssue(project, 3));
        markDone(done);

        SprintReportDTO r = sprintAnalyticsService.getSprintReport(sprint.getId());
        assertEquals(2, r.getInitialIssueCount());
        assertEquals(1, r.getDoneCount());
        assertEquals(1, r.getNotDoneCount());
        assertEquals(5, r.getVelocity());
        assertEquals(3, r.getRemainingEstimation());
    }

    private Project newProject() {
        return projectRepository.save(createProjectEntity());   // own project: setUp already has an active sprint
    }

    private Integer newIssue(Project project, Integer estimation) {
        IssueMRO mro = createDefaultIssue(project.getId());
        mro.setEstimation(estimation);
        return issueService.createIssue(mro).getIssueID();
    }

    private Sprint startedSprint(Project project, Integer... issueIds) {
        Sprint sprint = createSprintEntity(project, Boolean.FALSE);
        sprint.setStartDate(null);   // startSprint sets it to now, after the issues were added
        sprint = sprintRepository.save(sprint);
        for (Integer issueId : issueIds) {
            sprintService.addIssueToSprint(issueId, sprint.getId());
        }
        sprintService.startSprint(sprint.getId());
        return sprint;
    }

    private void markDone(Integer issueId) {
        for (Integer statusId : List.of(IN_PROGRESS.getStatusID(), CODE_REVIEW.getStatusID(), IN_TESTS.getStatusID(), DONE.getStatusID())) {
            issueService.changeIssueStatus(issueId, statusId);
        }
    }

    @Test
    void notExistingSprint_throws() {
        assertThrows(ResourceNotFoundException.class,
                () -> sprintAnalyticsService.getSprintReport(-1));
    }

    // --- burndown ---

    private static final int ISSUE_A = 9001;
    private static final int ISSUE_B = 9002;
    private static final int ISSUE_C = 9003;
    private static final int ISSUE_D = 9004;
    private static final int ISSUE_E = 9005;

    private ZonedDateTime day0;   // sprint start (12:00), the sprint is closed on day 3 at 20:00
    private ZonedDateTime closedAt;

    private Sprint closedSprintOverFourDays() {
        day0 = ZonedDateTime.now().minusDays(10).withHour(12).withMinute(0).withSecond(0).withNano(0);
        closedAt = day0.plusDays(3).withHour(20);
        sprint.setStartDate(day0);
        sprint.setEndDate(null);
        sprint.setActive(Boolean.FALSE);
        sprint.setIsDone(Boolean.TRUE);
        sprint.setClosedAt(closedAt);
        return sprintRepository.save(sprint);
    }

    private void snapshot(int issueId, Integer sprintId, Integer statusId, Integer estimation, ZonedDateTime at) {
        issueHistoryRepository.save(IssueHistory.builder()
                .issueId(issueId).sprintId(sprintId).statusId(statusId).estimation(estimation).changedAt(at).build());
    }

    private List<Integer> remaining(BurndownDTO burndown) {
        return burndown.getPoints().stream().map(p -> p.getRemaining()).toList();
    }

    @Test
    void burndown_scopeChangesAndCompletionMovePoints() {
        Sprint s = closedSprintOverFourDays();
        int id = s.getId();
        int todo = TO_DO.getStatusID();
        snapshot(ISSUE_A, id, todo, 5, day0.minusHours(3));
        snapshot(ISSUE_B, id, todo, 3, day0.minusHours(3));
        snapshot(ISSUE_B, id, DONE.getStatusID(), 3, day0.plusDays(1).plusHours(1));   // done on day 1
        snapshot(ISSUE_C, id, todo, 8, day0.plusDays(2).plusHours(1));                 // added on day 2
        snapshot(ISSUE_C, null, todo, 8, day0.plusDays(3).plusHours(3));               // removed on day 3
        snapshot(ISSUE_A, null, todo, 5, closedAt);                                    // unfinished, moved back on close

        BurndownDTO b = sprintAnalyticsService.getSprintBurndown(id);

        assertEquals("STORY_POINTS", b.getUnit());
        assertEquals(List.of(8, 5, 13, 5), remaining(b));
        assertEquals(day0.toLocalDate(), b.getPoints().get(0).getDate());
        assertEquals(closedAt.toLocalDate(), b.getPoints().get(3).getDate());
    }

    @Test
    void burndown_issueAddedMidSprint_raisesRemainingFromDayOfChange() {
        Sprint s = closedSprintOverFourDays();
        int id = s.getId();
        snapshot(ISSUE_A, id, TO_DO.getStatusID(), 5, day0.minusHours(3));
        snapshot(ISSUE_C, id, TO_DO.getStatusID(), 8, day0.plusDays(2).plusHours(1));   // added on day 2

        BurndownDTO b = sprintAnalyticsService.getSprintBurndown(id);

        assertEquals(List.of(5, 5, 13, 13), remaining(b));
    }

    @Test
    void burndown_issueRemovedMidSprint_lowersRemainingFromDayOfChange() {
        Sprint s = closedSprintOverFourDays();
        int id = s.getId();
        snapshot(ISSUE_A, id, TO_DO.getStatusID(), 5, day0.minusHours(3));
        snapshot(ISSUE_C, id, TO_DO.getStatusID(), 8, day0.minusHours(3));
        snapshot(ISSUE_C, null, TO_DO.getStatusID(), 8, day0.plusDays(2).plusHours(1));   // removed on day 2

        BurndownDTO b = sprintAnalyticsService.getSprintBurndown(id);

        assertEquals(List.of(13, 13, 5, 5), remaining(b));
    }

    @Test
    void burndown_pointsAreChronological_oneConsecutiveDayEach() {
        Sprint s = closedSprintOverFourDays();
        snapshot(ISSUE_A, s.getId(), TO_DO.getStatusID(), 5, day0.minusHours(3));

        List<LocalDate> dates = sprintAnalyticsService.getSprintBurndown(s.getId()).getPoints().stream()
                .map(p -> p.getDate()).toList();

        assertEquals(4, dates.size());
        assertEquals(day0.toLocalDate(), dates.get(0));
        for (int i = 1; i < dates.size(); i++) {
            assertEquals(dates.get(i - 1).plusDays(1), dates.get(i));
        }
    }

    @Test
    void burndown_remainingNeverNegative() {
        Sprint s = closedSprintOverFourDays();
        int id = s.getId();
        snapshot(ISSUE_A, id, TO_DO.getStatusID(), -4, day0.minusHours(3));   // invalid data must not push the chart below 0
        snapshot(ISSUE_B, id, DONE.getStatusID(), 3, day0.minusHours(3));

        BurndownDTO b = sprintAnalyticsService.getSprintBurndown(id);

        assertTrue(remaining(b).stream().allMatch(r -> r >= 0));
        assertEquals(List.of(0, 0, 0, 0), remaining(b));
    }

    @Test
    void burndown_sprintWithoutEstimations_allZeros() {
        Sprint s = closedSprintOverFourDays();
        snapshot(ISSUE_A, s.getId(), TO_DO.getStatusID(), null, day0.minusHours(1));
        snapshot(ISSUE_B, s.getId(), DONE.getStatusID(), 0, day0.minusHours(1));

        BurndownDTO b = sprintAnalyticsService.getSprintBurndown(s.getId());

        assertEquals(List.of(0, 0, 0, 0), remaining(b));
    }

    @Test
    void burndown_sprintWithoutHistory_flatLineFromCurrentIssues() {
        issue(TO_DO.getStatusID(), 3);
        issue(DONE.getStatusID(), 5);

        BurndownDTO b = sprintAnalyticsService.getSprintBurndown(sprint.getId());

        assertEquals(1, b.getPoints().size());
        assertEquals(8, b.getPoints().get(0).getRemaining());
    }

    @Test
    void burndown_sprintNotStarted_noPoints() {
        sprint.setStartDate(null);
        sprintRepository.save(sprint);

        BurndownDTO b = sprintAnalyticsService.getSprintBurndown(sprint.getId());

        assertEquals("STORY_POINTS", b.getUnit());
        assertEquals(0, b.getPoints().size());
    }

    @Test
    void burndown_notExistingSprint_throws() {
        assertThrows(ResourceNotFoundException.class, () -> sprintAnalyticsService.getSprintBurndown(-1));
    }

    // --- burnup ---

    private List<Integer> completed(BurnupDTO burnup) {
        return burnup.getPoints().stream().map(p -> p.getCompleted()).toList();
    }

    private List<Integer> totalScope(BurnupDTO burnup) {
        return burnup.getPoints().stream().map(p -> p.getTotalScope()).toList();
    }

    @Test
    void burnup_scopeChangesAndCompletionMovePoints() {
        Sprint s = closedSprintOverFourDays();
        int id = s.getId();
        int todo = TO_DO.getStatusID();
        snapshot(ISSUE_A, id, todo, 5, day0.minusHours(3));
        snapshot(ISSUE_B, id, todo, 3, day0.minusHours(3));
        snapshot(ISSUE_B, id, DONE.getStatusID(), 3, day0.plusDays(1).plusHours(1));   // done on day 1
        snapshot(ISSUE_C, id, todo, 8, day0.plusDays(2).plusHours(1));                 // added on day 2
        snapshot(ISSUE_C, null, todo, 8, day0.plusDays(3).plusHours(3));               // removed on day 3
        snapshot(ISSUE_A, null, todo, 5, closedAt);                                    // unfinished, moved back on close

        BurnupDTO b = sprintAnalyticsService.getSprintBurnup(id);

        assertEquals("STORY_POINTS", b.getUnit());
        assertEquals(List.of(0, 3, 3, 3), completed(b));
        assertEquals(List.of(8, 8, 16, 8), totalScope(b));
        assertEquals(day0.toLocalDate(), b.getPoints().get(0).getDate());
        assertEquals(closedAt.toLocalDate(), b.getPoints().get(3).getDate());
    }

    @Test
    void burnup_issueAddedMidSprint_raisesTotalScopeFromDayOfChange() {
        Sprint s = closedSprintOverFourDays();
        int id = s.getId();
        snapshot(ISSUE_A, id, TO_DO.getStatusID(), 5, day0.minusHours(3));
        snapshot(ISSUE_C, id, TO_DO.getStatusID(), 8, day0.plusDays(2).plusHours(1));   // added on day 2

        BurnupDTO b = sprintAnalyticsService.getSprintBurnup(id);

        assertEquals(List.of(5, 5, 13, 13), totalScope(b));
        assertEquals(List.of(0, 0, 0, 0), completed(b));
    }

    @Test
    void burnup_issueRemovedMidSprint_lowersTotalScopeFromDayOfChange() {
        Sprint s = closedSprintOverFourDays();
        int id = s.getId();
        snapshot(ISSUE_A, id, TO_DO.getStatusID(), 5, day0.minusHours(3));
        snapshot(ISSUE_C, id, TO_DO.getStatusID(), 8, day0.minusHours(3));
        snapshot(ISSUE_C, null, TO_DO.getStatusID(), 8, day0.plusDays(2).plusHours(1));   // removed on day 2

        BurnupDTO b = sprintAnalyticsService.getSprintBurnup(id);

        assertEquals(List.of(13, 13, 5, 5), totalScope(b));
        assertEquals(List.of(0, 0, 0, 0), completed(b));
    }

    @Test
    void burnup_completedIsCumulative() {
        Sprint s = closedSprintOverFourDays();
        int id = s.getId();
        int todo = TO_DO.getStatusID();
        snapshot(ISSUE_A, id, todo, 5, day0.minusHours(3));
        snapshot(ISSUE_B, id, todo, 3, day0.minusHours(3));
        snapshot(ISSUE_A, id, DONE.getStatusID(), 5, day0.plusDays(1).plusHours(1));   // done on day 1
        snapshot(ISSUE_B, id, DONE.getStatusID(), 3, day0.plusDays(2).plusHours(1));   // done on day 2

        BurnupDTO b = sprintAnalyticsService.getSprintBurnup(id);

        assertEquals(List.of(0, 5, 8, 8), completed(b));
        assertEquals(List.of(8, 8, 8, 8), totalScope(b));
    }

    @Test
    void burnup_issueFromOtherSprint_doesNotAffectResult() {
        Sprint s = closedSprintOverFourDays();
        int id = s.getId();
        Sprint other = sprintRepository.save(createSprintEntity(s.getProject(), Boolean.FALSE));
        int todo = TO_DO.getStatusID();
        snapshot(ISSUE_A, id, todo, 5, day0.minusHours(3));
        snapshot(ISSUE_D, other.getId(), DONE.getStatusID(), 20, day0.minusHours(3));   // only ever in the other sprint
        snapshot(ISSUE_E, id, todo, 3, day0.minusHours(3));
        snapshot(ISSUE_E, other.getId(), DONE.getStatusID(), 3, day0.plusDays(1).plusHours(1));   // moved to the other sprint and done there

        BurnupDTO b = sprintAnalyticsService.getSprintBurnup(id);

        assertEquals(List.of(8, 5, 5, 5), totalScope(b));
        assertEquals(List.of(0, 0, 0, 0), completed(b));
    }

    @Test
    void burnup_pointsAreChronological_oneConsecutiveDayEach() {
        Sprint s = closedSprintOverFourDays();
        snapshot(ISSUE_A, s.getId(), TO_DO.getStatusID(), 5, day0.minusHours(3));

        List<LocalDate> dates = sprintAnalyticsService.getSprintBurnup(s.getId()).getPoints().stream()
                .map(p -> p.getDate()).toList();

        assertEquals(4, dates.size());
        assertEquals(day0.toLocalDate(), dates.get(0));
        for (int i = 1; i < dates.size(); i++) {
            assertEquals(dates.get(i - 1).plusDays(1), dates.get(i));
        }
    }

    @Test
    void burnup_sprintWithoutEstimations_allZeros_scopeNotNull() {
        Sprint s = closedSprintOverFourDays();
        snapshot(ISSUE_A, s.getId(), TO_DO.getStatusID(), null, day0.minusHours(1));
        snapshot(ISSUE_B, s.getId(), DONE.getStatusID(), 0, day0.minusHours(1));

        BurnupDTO b = sprintAnalyticsService.getSprintBurnup(s.getId());

        assertEquals(List.of(0, 0, 0, 0), completed(b));
        assertEquals(List.of(0, 0, 0, 0), totalScope(b));
    }

    @Test
    void burnup_sharesDaysWithBurndown() {
        Sprint s = closedSprintOverFourDays();
        s.setEndDate(day0.plusDays(1).withHour(18));   // planned end before the sprint was closed
        sprintRepository.save(s);
        snapshot(ISSUE_A, s.getId(), TO_DO.getStatusID(), 5, day0.minusHours(3));

        List<LocalDate> burnupDates = sprintAnalyticsService.getSprintBurnup(s.getId()).getPoints().stream()
                .map(p -> p.getDate()).toList();
        List<LocalDate> burndownDates = sprintAnalyticsService.getSprintBurndown(s.getId()).getPoints().stream()
                .map(p -> p.getDate()).toList();

        assertEquals(2, burnupDates.size());
        assertEquals(burndownDates, burnupDates);
    }

    @Test
    void burnup_sprintWithoutHistory_scopeIsNull_completedFromCurrentIssues() {
        issue(TO_DO.getStatusID(), 3);
        issue(DONE.getStatusID(), 5);

        BurnupDTO b = sprintAnalyticsService.getSprintBurnup(sprint.getId());

        assertEquals(1, b.getPoints().size());
        assertEquals(5, b.getPoints().get(0).getCompleted());
        assertNull(b.getPoints().get(0).getTotalScope());
    }

    @Test
    void burnup_sprintNotStarted_noPoints() {
        sprint.setStartDate(null);
        sprintRepository.save(sprint);

        BurnupDTO b = sprintAnalyticsService.getSprintBurnup(sprint.getId());

        assertEquals("STORY_POINTS", b.getUnit());
        assertEquals(0, b.getPoints().size());
    }

    @Test
    void burnup_notExistingSprint_throws() {
        assertThrows(ResourceNotFoundException.class, () -> sprintAnalyticsService.getSprintBurnup(-1));
    }

    // --- sprint comparison & date filtering ---

    @Test
    void compareProjectSprints_returnsChronologicalSprintsAndAggregates() {
        Project project = newProject();
        ZonedDateTime base = ZonedDateTime.now().minusDays(20).withHour(10).withMinute(0).withSecond(0).withNano(0);

        Sprint s1 = createSprintEntity(project, Boolean.FALSE);
        s1.setName("Sprint 1");
        s1.setStartDate(base);
        s1.setEndDate(base.plusDays(7));
        s1.setClosedAt(base.plusDays(7));
        s1.setIsDone(Boolean.TRUE);
        s1 = sprintRepository.save(s1);

        Issue s1Done = createIssueEntityWithSprint(s1);
        s1Done.setIssueStatus(issueStatusRepository.findById(DONE.getStatusID()).orElseThrow());
        s1Done.setEstimation(8);
        issueRepository.save(s1Done);

        Issue s1Todo = createIssueEntityWithSprint(s1);
        s1Todo.setIssueStatus(issueStatusRepository.findById(TO_DO.getStatusID()).orElseThrow());
        s1Todo.setEstimation(2);
        issueRepository.save(s1Todo);

        Sprint s2 = createSprintEntity(project, Boolean.TRUE);
        s2.setName("Sprint 2");
        s2.setStartDate(base.plusDays(8));
        s2.setEndDate(base.plusDays(15));
        s2 = sprintRepository.save(s2);

        Issue s2Done = createIssueEntityWithSprint(s2);
        s2Done.setIssueStatus(issueStatusRepository.findById(DONE.getStatusID()).orElseThrow());
        s2Done.setEstimation(4);
        issueRepository.save(s2Done);

        // a sprint of another project in the same date range must not leak into the result
        Sprint foreign = createSprintEntity(newProject(), Boolean.FALSE);
        foreign.setName("Foreign");
        foreign.setStartDate(base.plusDays(1));
        foreign.setEndDate(base.plusDays(6));
        foreign = sprintRepository.save(foreign);
        Issue foreignDone = createIssueEntityWithSprint(foreign);
        foreignDone.setIssueStatus(issueStatusRepository.findById(DONE.getStatusID()).orElseThrow());
        foreignDone.setEstimation(100);
        issueRepository.save(foreignDone);

        SprintComparisonDTO comparison = sprintAnalyticsService.compareProjectSprints(project.getId(), null, null);

        assertEquals(project.getId(), comparison.getProjectId());
        assertEquals(2, comparison.getSprintCount());
        assertEquals(12, comparison.getTotalVelocity());
        assertEquals(6.0, comparison.getAverageVelocity());
        assertEquals("Sprint 1", comparison.getSprints().get(0).getSprintName());
        assertEquals(50.0, comparison.getSprints().get(0).getCompletionRate());
        assertEquals("Sprint 2", comparison.getSprints().get(1).getSprintName());
        assertEquals(100.0, comparison.getSprints().get(1).getCompletionRate());
    }

    @Test
    void compareProjectSprints_emptyProject_returnsZeros() {
        Project emptyProject = newProject();

        SprintComparisonDTO comparison = sprintAnalyticsService.compareProjectSprints(emptyProject.getId(), null, null);

        assertEquals(0, comparison.getSprintCount());
        assertEquals(0, comparison.getTotalVelocity());
        assertEquals(0.0, comparison.getAverageVelocity());
        assertTrue(comparison.getSprints().isEmpty());
    }

    @Test
    void compareProjectSprints_filtersByDateRangeInclusive() {
        Project project = newProject();
        ZonedDateTime base = ZonedDateTime.of(2026, 5, 1, 10, 0, 0, 0, ZonedDateTime.now().getZone());

        Sprint early = createSprintEntity(project, Boolean.FALSE);
        early.setName("Early");
        early.setStartDate(base);
        early.setEndDate(base.plusDays(5));
        sprintRepository.save(early);

        // starts before `from` but ends inside the range, so it overlaps and must be returned
        Sprint straddling = createSprintEntity(project, Boolean.FALSE);
        straddling.setName("Straddling");
        straddling.setStartDate(base.plusDays(4));
        straddling.setEndDate(base.plusDays(9));
        sprintRepository.save(straddling);

        Sprint middle = createSprintEntity(project, Boolean.FALSE);
        middle.setName("Middle");
        middle.setStartDate(base.plusDays(10));
        middle.setEndDate(base.plusDays(15));
        sprintRepository.save(middle);

        Sprint late = createSprintEntity(project, Boolean.FALSE);
        late.setName("Late");
        late.setStartDate(base.plusDays(25));
        late.setEndDate(base.plusDays(30));
        sprintRepository.save(late);

        Sprint unscheduled = createSprintEntity(project, Boolean.FALSE);
        unscheduled.setName("Unscheduled");
        unscheduled.setStartDate(null);
        sprintRepository.save(unscheduled);

        SprintComparisonDTO filtered = sprintAnalyticsService.compareProjectSprints(
                project.getId(),
                LocalDate.of(2026, 5, 8),
                LocalDate.of(2026, 5, 20)
        );

        assertEquals(2, filtered.getSprintCount());
        assertEquals("Straddling", filtered.getSprints().get(0).getSprintName());
        assertEquals("Middle", filtered.getSprints().get(1).getSprintName());
    }

    @Test
    void compareProjectSprints_fromAfterTo_throwsBusinessRuleException() {
        Project project = newProject();
        LocalDate from = LocalDate.of(2026, 6, 10);
        LocalDate to = LocalDate.of(2026, 6, 1);

        assertThrows(BusinessRuleException.class,
                () -> sprintAnalyticsService.compareProjectSprints(project.getId(), from, to));
    }

    @Test
    void compareProjectSprints_unknownProject_throwsResourceNotFound() {
        assertThrows(ResourceNotFoundException.class,
                () -> sprintAnalyticsService.compareProjectSprints(-1, null, null));
    }

    // --- CSV export ---

    @Test
    void exportSprintReportCsv_returnsHeaderAndEscapedValues() {
        sprint.setName("Sprint \"Alpha\", Q2");
        sprintRepository.save(sprint);
        issue(DONE.getStatusID(), 5);
        issue(TO_DO.getStatusID(), 3);

        String csv = sprintAnalyticsService.exportSprintReportCsv(sprint.getId());
        String[] lines = csv.split("\n");

        assertEquals(2, lines.length);
        assertEquals("sprintId,sprintName,projectId,startDate,endDate,initialIssueCount,doneCount,notDoneCount,velocity,remainingEstimation", lines[0]);
        assertTrue(lines[1].contains("\"Sprint \"\"Alpha\"\", Q2\""));
        assertTrue(lines[1].endsWith(",2,1,1,5,3"));
    }

    @Test
    void exportSprintReportCsv_writesDatesAsIsoOffsetLikeJson() {
        sprint.setStartDate(ZonedDateTime.of(2026, 11, 17, 9, 0, 0, 0, ZoneId.of("Europe/Warsaw")));
        sprint.setEndDate(null);
        sprintRepository.save(sprint);

        String row = sprintAnalyticsService.exportSprintReportCsv(sprint.getId()).split("\n")[1];

        // seconds always present, offset instead of a [Region/Zone] suffix, empty field for a missing date
        assertTrue(row.matches(".*,2026-11-17T\\d{2}:00:00(Z|[+-]\\d{2}:\\d{2}),,.*"), row);
        assertFalse(row.contains("["), row);
    }

    @Test
    void exportProjectSprintsComparisonCsv_returnsHeaderAndRows() {
        Project project = newProject();
        Sprint s = createSprintEntity(project, Boolean.TRUE);
        s.setName("Sprint CSV");
        s = sprintRepository.save(s);

        Issue done = createIssueEntityWithSprint(s);
        done.setIssueStatus(issueStatusRepository.findById(DONE.getStatusID()).orElseThrow());
        done.setEstimation(7);
        issueRepository.save(done);

        String csv = sprintAnalyticsService.exportProjectSprintsComparisonCsv(project.getId(), null, null);
        String[] lines = csv.split("\n");

        assertEquals(2, lines.length);
        assertTrue(lines[0].startsWith("sprintId,sprintName,projectId,startDate,endDate,closedAt,active,isDone,"));
        assertTrue(lines[1].startsWith(s.getId() + ",Sprint CSV," + project.getId() + ","), lines[1]);
        assertTrue(lines[1].endsWith(",1,1,0,7,0,100.00"));
    }

    @Test
    void exportProjectSprintsComparisonCsv_emptyProject_returnsHeaderOnly() {
        String csv = sprintAnalyticsService.exportProjectSprintsComparisonCsv(newProject().getId(), null, null);

        assertEquals("sprintId,sprintName,projectId,startDate,endDate,closedAt,active,isDone,"
                + "initialIssueCount,doneCount,notDoneCount,velocity,remainingEstimation,completionRate\n", csv);
    }

    @Test
    void exportProjectSprintsComparisonCsv_respectsDateFilter() {
        Project project = newProject();
        ZonedDateTime base = ZonedDateTime.of(2026, 5, 1, 10, 0, 0, 0, ZonedDateTime.now().getZone());

        Sprint inRange = createSprintEntity(project, Boolean.FALSE);
        inRange.setName("In range");
        inRange.setStartDate(base);
        inRange.setEndDate(base.plusDays(5));
        sprintRepository.save(inRange);

        Sprint outOfRange = createSprintEntity(project, Boolean.FALSE);
        outOfRange.setName("Out of range");
        outOfRange.setStartDate(base.plusDays(20));
        outOfRange.setEndDate(base.plusDays(25));
        sprintRepository.save(outOfRange);

        String csv = sprintAnalyticsService.exportProjectSprintsComparisonCsv(
                project.getId(), LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 10));
        String[] lines = csv.split("\n");

        assertEquals(2, lines.length);
        assertTrue(lines[1].contains("In range"), lines[1]);
    }
}