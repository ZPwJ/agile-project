package io.github.student.agile.integration;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.domain.Backlog;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.repository.BacklogRepository;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.SprintService;
import io.github.student.agile.resource.service.UserService;
import io.github.student.agile.analytics.service.VelocityService;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.util.HashSet;
import java.util.Set;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithIssueStatus;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_PROGRESS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(classes = TestConfiguration.class)
@Transactional
class VelocityIntegrationTest {

    @Autowired
    private VelocityService velocityService;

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
    private BacklogRepository backlogRepository;

    @MockBean
    private UserService userService;

    private Project project;

    @BeforeEach
    void setUp() {
        Mockito.when(userService.getCurrentLoggedUser())
                .thenReturn(createCurrentLoggedInUser());

        project = projectRepository.save(createProjectEntity());
    }

    @Test
    void calculateVelocity_beforeAndAfterSprintCompletion() {

        Sprint sprint = sprintRepository.save(
                createSprintEntity(project, true));

        Issue firstDoneIssue = createIssueEntityWithIssueStatus(
                issueStatusRepository.getReferenceById(DONE.getStatusID()));

        firstDoneIssue.setEstimation(5);
        firstDoneIssue.setSprint(sprint);
        issueRepository.save(firstDoneIssue);

        Issue secondDoneIssue = createIssueEntityWithIssueStatus(
                issueStatusRepository.getReferenceById(DONE.getStatusID()));

        secondDoneIssue.setEstimation(3);
        secondDoneIssue.setSprint(sprint);
        issueRepository.save(secondDoneIssue);

        Issue unfinishedIssue = createIssueEntityWithIssueStatus(
                issueStatusRepository.getReferenceById(IN_PROGRESS.getStatusID()));

        unfinishedIssue.setEstimation(10);
        unfinishedIssue.setSprint(sprint);
        issueRepository.save(unfinishedIssue);

        Set<Issue> issues = Set.of(
                firstDoneIssue,
                secondDoneIssue,
                unfinishedIssue
        );

        Backlog backlog = project.getBacklog();
        backlog.setIssues(new HashSet<>(issues));
        backlogRepository.save(backlog);

        sprint.setSprintIssues(new HashSet<>(issues));
        sprintRepository.save(sprint);

        assertEquals(8, velocityService.calculateVelocity(sprint.getId()));

        sprintService.stopSprint(project.getId());

        Sprint completedSprint = sprintRepository.findById(sprint.getId())
                .orElseThrow();

        assertTrue(completedSprint.getIsDone());
        assertFalse(completedSprint.getActive());
        assertNull(unfinishedIssue.getSprint());
        assertEquals(8, velocityService.calculateVelocity(sprint.getId()));
    }
}