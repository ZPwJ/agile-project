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
import io.github.student.agile.resource.service.IssueHistoryService;
import io.github.student.agile.resource.service.SprintAnalyticsService;
import io.github.student.agile.resource.service.UserService;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithSprint;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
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

    @Test
    void notExistingSprint_throws() {
        assertThrows(ResourceNotFoundException.class,
                () -> sprintAnalyticsService.getSprintReport(-1));
    }
}