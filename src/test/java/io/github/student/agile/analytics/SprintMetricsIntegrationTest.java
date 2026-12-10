package io.github.student.agile.analytics;

import io.github.student.agile.analytics.service.SprintMetrics;
import io.github.student.agile.analytics.service.SprintMetricsService;
import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.dictionary.IssueStatusID;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.IssueService;
import io.github.student.agile.resource.service.SprintService;
import io.github.student.agile.resource.service.UserService;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.util.List;
import java.util.Map;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithIssueStatus;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@SpringBootTest(classes = TestConfiguration.class)
@Transactional
class SprintMetricsIntegrationTest {

    @Autowired
    private SprintMetricsService sprintMetricsService;

    @Autowired
    private SprintService sprintService;

    @Autowired
    private IssueService issueService;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private IssueRepository issueRepository;

    @Autowired
    private IssueStatusRepository issueStatusRepository;

    @Autowired
    private EntityManager entityManager;

    @MockBean
    private UserService userService;

    private Project project;

    @BeforeEach
    void setUp() {
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
        project = projectRepository.save(createProjectEntity());
    }

    @Test
    void currentIssues_areAggregatedPerSprint() {

        Sprint sprint = saveSprint("First");
        Sprint otherSprint = saveSprint("Second");
        Sprint emptySprint = saveSprint("Empty");
        saveIssue(sprint, 5, IssueStatusID.DONE);
        saveIssue(sprint, null, IssueStatusID.DONE);
        saveIssue(sprint, 3, IssueStatusID.IN_PROGRESS);
        saveIssue(sprint, -2, IssueStatusID.TO_DO);
        saveIssue(sprint, 1, null);
        saveIssue(otherSprint, 8, IssueStatusID.DONE);
        saveIssue(null, 13, IssueStatusID.DONE);
        reload();

        Map<Integer, SprintMetrics> metrics = sprintMetricsService.calculate(
                sprintRepository.findAllById(List.of(sprint.getId(), otherSprint.getId(), emptySprint.getId())));

        assertEquals(new SprintMetrics(false, null, 2, 3, 5, 4), metrics.get(sprint.getId()));
        assertEquals(new SprintMetrics(false, null, 1, 0, 8, 0), metrics.get(otherSprint.getId()));
        assertEquals(new SprintMetrics(false, null, 0, 0, 0, 0), metrics.get(emptySprint.getId()));
    }

    @Test
    void closedSprint_isCalculatedFromTheEventLog() {

        Sprint sprint = saveSprint("First");
        Issue finished = saveIssue(null, 5, IssueStatusID.TO_DO);
        Issue unfinished = saveIssue(null, 3, IssueStatusID.TO_DO);
        sprintService.addIssueToSprint(finished.getId(), sprint.getId());
        sprintService.addIssueToSprint(unfinished.getId(), sprint.getId());
        sprintService.startSprint(sprint.getId());
        for (IssueStatusID status : List.of(IssueStatusID.IN_PROGRESS, IssueStatusID.CODE_REVIEW,
                IssueStatusID.IN_TESTS, IssueStatusID.DONE)) {
            issueService.changeIssueStatus(finished.getId(), status.getStatusID());
        }
        sprintService.stopSprint(project.getId());
        reload();

        SprintMetrics metrics = sprintMetricsService.calculate(
                sprintRepository.findById(sprint.getId()).orElseThrow());

        assertEquals(new SprintMetrics(true, 2, 1, 1, 5, 3), metrics);
    }

    private Sprint saveSprint(String name) {
        Sprint sprint = createSprintEntity(project, false);
        sprint.setName(name);
        return sprintRepository.save(sprint);
    }

    private Issue saveIssue(Sprint sprint, Integer estimation, IssueStatusID status) {
        Issue issue = createIssueEntityWithIssueStatus(
                status == null ? null : issueStatusRepository.findById(status.getStatusID()).orElseThrow());
        issue.setEstimation(estimation);
        issue.setProjectID(project.getId());
        issue.setSprint(sprint);
        return issueRepository.save(issue);
    }

    /**
     * Makes the following reads come from the database instead of the persistence context.
     */
    private void reload() {
        entityManager.flush();
        entityManager.clear();
    }
}
