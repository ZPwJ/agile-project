package io.github.student.agile.service;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.SprintReportDTO;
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
import static org.junit.jupiter.api.Assertions.assertThrows;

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
}