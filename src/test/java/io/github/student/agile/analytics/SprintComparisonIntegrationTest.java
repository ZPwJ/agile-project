
package io.github.student.agile.analytics;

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
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.ZonedDateTime;
import java.util.List;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithIssueStatus;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.builder.UserBuilder.prepareAnotherUserMock;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(classes = TestConfiguration.class)
@Transactional
class SprintComparisonIntegrationTest {

    @Autowired
    private MockMvc mvc;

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
        when(userService.getCurrentLoggedUser())
                .thenReturn(createCurrentLoggedInUser());

        project = projectRepository.save(createProjectEntity());
    }

    @Test
    void comparison_returnsCorrectSprintMetrics() throws Exception {

        Sprint sprint = saveSprint(project, "Finished", null);

        Issue completed = saveIssue(5);
        Issue completedWithoutEstimation = saveIssue(null);
        Issue incomplete = saveIssue(3);

        for (Issue issue : List.of(
                completed, completedWithoutEstimation, incomplete)) {
            sprintService.addIssueToSprint(issue.getId(), sprint.getId());
        }

        sprintService.startSprint(sprint.getId());

        complete(completed);
        complete(completedWithoutEstimation);

        sprintService.stopSprint(project.getId());

        getComparison(project.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(project.getId()))
                .andExpect(jsonPath("$.unit").value("STORY_POINTS"))
                .andExpect(jsonPath("$.sprints", hasSize(1)))
                .andExpect(jsonPath("$.sprints[0].sprintId").value(sprint.getId()))
                .andExpect(jsonPath("$.sprints[0].sprintName").value("Finished"))
                .andExpect(jsonPath("$.sprints[0].state").value("FINISHED"))
                .andExpect(jsonPath("$.sprints[0].startDate").isString())
                .andExpect(jsonPath("$.sprints[0].endDate").isString())
                .andExpect(jsonPath("$.sprints[0].historyAvailable").value(true))
                .andExpect(jsonPath("$.sprints[0].completedIssueCount").value(2))
                .andExpect(jsonPath("$.sprints[0].incompleteIssueCount").value(1))
                .andExpect(jsonPath("$.sprints[0].velocity").value(5));
    }

    @Test
    void comparison_includesSprintWithoutCompletedIssues() throws Exception {

        Sprint sprint = saveSprint(project, "Planned", null);

        Issue issue = saveIssue(8);
        sprintService.addIssueToSprint(issue.getId(), sprint.getId());

        getComparison(project.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprints", hasSize(1)))
                .andExpect(jsonPath("$.sprints[0].sprintId").value(sprint.getId()))
                .andExpect(jsonPath("$.sprints[0].state").value("PLANNED"))
                .andExpect(jsonPath("$.sprints[0].historyAvailable").value(false))
                .andExpect(jsonPath("$.sprints[0].completedIssueCount").value(0))
                .andExpect(jsonPath("$.sprints[0].incompleteIssueCount").value(1))
                .andExpect(jsonPath("$.sprints[0].velocity").value(0));
    }

    @Test
    void comparison_includesEmptySprint() throws Exception {

        Sprint sprint = saveSprint(project, "Empty", null);

        getComparison(project.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprints", hasSize(1)))
                .andExpect(jsonPath("$.sprints[0].sprintId").value(sprint.getId()))
                .andExpect(jsonPath("$.sprints[0].completedIssueCount").value(0))
                .andExpect(jsonPath("$.sprints[0].incompleteIssueCount").value(0))
                .andExpect(jsonPath("$.sprints[0].velocity").value(0));
    }

    @Test
    void comparison_ordersSprintsByStartDateAndId() throws Exception {

        ZonedDateTime earlyDate =
                ZonedDateTime.parse("2026-03-01T09:00:00Z");

        ZonedDateTime lateDate =
                ZonedDateTime.parse("2026-03-10T09:00:00Z");

        Sprint withoutDate = saveSprint(project, "Without date", null);
        Sprint late = saveSprint(project, "Late", lateDate);
        Sprint earlyFirst = saveSprint(project, "Early first", earlyDate);
        Sprint earlySecond = saveSprint(project, "Early second", earlyDate);

        getComparison(project.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprints", hasSize(4)))
                .andExpect(jsonPath("$.sprints[0].sprintId").value(earlyFirst.getId()))
                .andExpect(jsonPath("$.sprints[1].sprintId").value(earlySecond.getId()))
                .andExpect(jsonPath("$.sprints[2].sprintId").value(late.getId()))
                .andExpect(jsonPath("$.sprints[3].sprintId").value(withoutDate.getId()))
                .andExpect(jsonPath("$.sprints[3].startDate").value(nullValue()));
    }

    @Test
    void comparison_excludesSprintsFromOtherProjects() throws Exception {

        Sprint expected = saveSprint(project, "Expected", null);

        Project otherProject = createProjectEntity();
        otherProject.setName("Other project");
        otherProject = projectRepository.save(otherProject);

        saveSprint(otherProject, "Excluded", null);

        getComparison(project.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprints", hasSize(1)))
                .andExpect(jsonPath("$.sprints[0].sprintId").value(expected.getId()))
                .andExpect(jsonPath("$.sprints[0].sprintName").value("Expected"));
    }

    @Test
    void comparison_emptyProject_returnsEmptyList() throws Exception {

        getComparison(project.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(project.getId()))
                .andExpect(jsonPath("$.unit").value("STORY_POINTS"))
                .andExpect(jsonPath("$.sprints", hasSize(0)));
    }

    @Test
    void comparison_missingProject_returns404() throws Exception {

        getComparison(Integer.MAX_VALUE)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("PROJECT_NOT_FOUND"))
                .andExpect(jsonPath("$.message").isString())
                .andExpect(jsonPath("$.timestamp").isString())
                .andExpect(jsonPath("$.path").value(
                        "/api/scrum-project/" + Integer.MAX_VALUE
                                + "/sprint-comparison"))
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    void comparison_userOutsideProject_returns403() throws Exception {

        saveSprint(project, "Secret sprint", null);

        when(userService.getCurrentLoggedUser())
                .thenReturn(prepareAnotherUserMock());

        getComparison(project.getId())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
                .andExpect(jsonPath("$.sprints").doesNotExist());
    }

    @Test
    void comparison_preservesMissingDates() throws Exception {

        Sprint sprint = saveSprint(project, "Without dates", null);
        sprint.setEndDate(null);
        sprintRepository.save(sprint);

        getComparison(project.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprints", hasSize(1)))
                .andExpect(jsonPath("$.sprints[0].sprintId").value(sprint.getId()))
                .andExpect(jsonPath("$.sprints[0].startDate").value(nullValue()))
                .andExpect(jsonPath("$.sprints[0].endDate").value(nullValue()))
                .andExpect(jsonPath("$.sprints[0].historyAvailable").value(false));
    }

    @Test
    void comparison_finishedSprintWithoutHistory_preservesUnknownMetrics()
            throws Exception {

        Sprint sprint = saveSprint(
                project,
                "Legacy sprint",
                ZonedDateTime.parse("2026-03-01T09:00:00Z"));

        sprint.setEndDate(
                ZonedDateTime.parse("2026-03-10T15:00:00Z"));

        sprint.setActive(false);
        sprint.setIsDone(true);

        sprintRepository.save(sprint);

        getComparison(project.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprints", hasSize(1)))
                .andExpect(jsonPath("$.sprints[0].sprintId").value(sprint.getId()))
                .andExpect(jsonPath("$.sprints[0].state").value("FINISHED"))
                .andExpect(jsonPath("$.sprints[0].historyAvailable").value(false))
                .andExpect(jsonPath("$.sprints[0].completedIssueCount").value(0))
                .andExpect(jsonPath("$.sprints[0].incompleteIssueCount").value(nullValue()))
                .andExpect(jsonPath("$.sprints[0].velocity").value(0));
    }

    private ResultActions getComparison(Integer projectId) throws Exception {

        entityManager.flush();
        entityManager.clear();

        return mvc.perform(get(
                "/api/scrum-project/{projectId}/sprint-comparison",
                projectId));
    }

    private Sprint saveSprint(
            Project owner, String name, ZonedDateTime startDate) {

        Sprint sprint = createSprintEntity(owner, false);
        sprint.setName(name);
        sprint.setStartDate(startDate);
        sprint.setActive(false);
        sprint.setIsDone(false);

        return sprintRepository.save(sprint);
    }

    private Issue saveIssue(Integer estimation) {

        Issue issue = createIssueEntityWithIssueStatus(
                issueStatusRepository
                        .findById(IssueStatusID.TO_DO.getStatusID())
                        .orElseThrow());

        issue.setProjectID(project.getId());
        issue.setEstimation(estimation);

        return issueRepository.save(issue);
    }

    private void complete(Issue issue) {

        for (IssueStatusID status : List.of(
                IssueStatusID.IN_PROGRESS,
                IssueStatusID.CODE_REVIEW,
                IssueStatusID.IN_TESTS,
                IssueStatusID.DONE)) {

            issueService.changeIssueStatus(
                    issue.getId(), status.getStatusID());
        }
    }
}
