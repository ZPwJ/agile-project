
package io.github.student.agile.analytics;

import io.github.student.agile.analytics.dto.SprintState;
import io.github.student.agile.analytics.repository.SprintEventRepository;
import io.github.student.agile.analytics.service.SprintChartService;
import io.github.student.agile.analytics.service.SprintMetrics;
import io.github.student.agile.analytics.service.SprintMetricsService;
import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.config.demo.DemoDataInitializer;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.UserService;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static io.github.student.agile.builder.UserBuilder.createAnotherCurrentLoggedInUser;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@SpringBootTest(
        classes = TestConfiguration.class,
        properties = "app.demo.owner-username=demo-test-user"
)
@ActiveProfiles("demo")
@Import(DemoDataInitializer.class)
@Transactional
class DemoDataInitializerTest {

    private static final String DEMO_OWNER = "demo-test-user";
    private static final String DEMO_PROJECT = "Agile Analytics Demo";

    @Autowired
    private DemoDataInitializer initializer;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private IssueRepository issueRepository;

    @Autowired
    private SprintEventRepository sprintEventRepository;

    @Autowired
    private SprintMetricsService sprintMetricsService;

    @Autowired
    private SprintChartService sprintChartService;

    @Autowired
    private EntityManager entityManager;

    @MockBean
    private UserService userService;

    @BeforeEach
    void setUp() {
        when(userService.getCurrentLoggedUser())
                .thenReturn(createAnotherCurrentLoggedInUser(DEMO_OWNER));

        initializer.run();
        reload();
    }

    @Test
    void demoProject_isCreatedWithCorrectOwner() {

        Project project = getDemoProject();

        assertEquals(DEMO_PROJECT, project.getName());
        assertEquals(DEMO_OWNER, project.getProjectOwner());
        assertTrue(project.getUserIDs().contains(DEMO_OWNER));
        assertNotNull(project.getBacklog());
    }

    @Test
    void demoProject_containsThreeSprintStates() {

        List<Sprint> sprints = getDemoSprints();

        assertEquals(3, sprints.size());

        assertEquals(
                SprintState.FINISHED,
                SprintState.of(sprints.get(0))
        );

        assertEquals(
                SprintState.ACTIVE,
                SprintState.of(sprints.get(1))
        );

        assertEquals(
                SprintState.PLANNED,
                SprintState.of(sprints.get(2))
        );
    }

    @Test
    void finishedSprint_containsOnlyCompletedIssues() {

        Sprint finished = getSprint(SprintState.FINISHED);

        assertEquals(
                3,
                issueRepository.findAllBySprint(finished).size()
        );
    }

    @Test
    void activeSprint_containsIssueWithoutEstimation() {

        Sprint active = getSprint(SprintState.ACTIVE);

        var issues = issueRepository.findAllBySprint(active);

        assertEquals(6, issues.size());

        assertTrue(
                issues.stream()
                        .anyMatch(issue -> issue.getEstimation() == null)
        );
    }

    @Test
    void plannedSprint_isEmpty() {

        Sprint planned = getSprint(SprintState.PLANNED);

        assertTrue(
                issueRepository.findAllBySprint(planned).isEmpty()
        );

        assertTrue(
                sprintEventRepository
                        .findAllBySprintIdOrderByOccurredAtAscIdAsc(
                                planned.getId())
                        .isEmpty()
        );
    }

    @Test
    void finishedSprint_hasCorrectHistoricalMetrics() {

        Sprint finished = getSprint(SprintState.FINISHED);

        SprintMetrics metrics =
                sprintMetricsService.calculate(finished);

        assertTrue(metrics.historyAvailable());
        assertEquals(5, metrics.initialIssueCount());
        assertEquals(3, metrics.completedIssueCount());
        assertEquals(2, metrics.incompleteIssueCount());
        assertEquals(16, metrics.velocity());
        assertEquals(8, metrics.incompletePoints());
    }

    @Test
    void activeSprint_hasCorrectHistoricalMetrics() {

        Sprint active = getSprint(SprintState.ACTIVE);

        SprintMetrics metrics =
                sprintMetricsService.calculate(active);

        assertTrue(metrics.historyAvailable());
        assertEquals(6, metrics.initialIssueCount());
        assertEquals(2, metrics.completedIssueCount());
        assertEquals(4, metrics.incompleteIssueCount());
        assertEquals(13, metrics.velocity());
        assertEquals(19, metrics.incompletePoints());
    }

    @Test
    void demoSprints_generateChartPoints() {

        for (SprintState state : List.of(
                SprintState.FINISHED,
                SprintState.ACTIVE)) {

            Sprint sprint = getSprint(state);

            var burndown =
                    sprintChartService.getBurndown(sprint.getId());

            var burnup =
                    sprintChartService.getBurnup(sprint.getId());

            assertTrue(burndown.isHistoryAvailable());
            assertTrue(burnup.isHistoryAvailable());

            assertTrue(burndown.getPoints().size() > 1);
            assertTrue(burnup.getPoints().size() > 1);
        }
    }

    @Test
    void plannedSprint_hasNoChartHistory() {

        Sprint planned = getSprint(SprintState.PLANNED);

        var burndown =
                sprintChartService.getBurndown(planned.getId());

        var burnup =
                sprintChartService.getBurnup(planned.getId());

        assertFalse(burndown.isHistoryAvailable());
        assertFalse(burnup.isHistoryAvailable());

        assertTrue(burndown.getPoints().isEmpty());
        assertTrue(burnup.getPoints().isEmpty());
    }

    @Test
    void repeatedInitialization_doesNotCreateDuplicates() {

        long projectsBefore = projectRepository.count();
        long sprintsBefore = sprintRepository.count();
        long issuesBefore = issueRepository.count();
        long eventsBefore = sprintEventRepository.count();

        initializer.run();
        initializer.run();

        reload();

        assertEquals(projectsBefore, projectRepository.count());
        assertEquals(sprintsBefore, sprintRepository.count());
        assertEquals(issuesBefore, issueRepository.count());
        assertEquals(eventsBefore, sprintEventRepository.count());
    }

    private Project getDemoProject() {

        return projectRepository.findAll().stream()
                .filter(project ->
                        DEMO_PROJECT.equals(project.getName())
                                && DEMO_OWNER.equals(
                                project.getProjectOwner()))
                .findFirst()
                .orElseThrow();
    }

    private List<Sprint> getDemoSprints() {

        return sprintRepository.findAllByProjectIdOrdered(
                getDemoProject().getId());
    }

    private Sprint getSprint(SprintState state) {

        return getDemoSprints().stream()
                .filter(sprint -> SprintState.of(sprint) == state)
                .findFirst()
                .orElseThrow();
    }

    private void reload() {
        entityManager.flush();
        entityManager.clear();
    }
}
