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

import java.util.List;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithIssueStatus;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.builder.UserBuilder.prepareAnotherUserMock;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(classes = TestConfiguration.class)
@Transactional
class SprintReportIntegrationTest {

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
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
        project = projectRepository.save(createProjectEntity());
    }

    @Test
    void closedSprint_isReportedWithoutIssuesOfOtherSprints() throws Exception {

        Sprint sprint = saveSprint("Reported");
        Sprint otherSprint = saveSprint("Other");
        Issue finished = saveIssue(5);
        Issue finishedWithoutEstimation = saveIssue(null);
        Issue unfinished = saveIssue(3);
        Issue unfinishedWithoutEstimation = saveIssue(null);
        for (Issue issue : List.of(finished, finishedWithoutEstimation, unfinished, unfinishedWithoutEstimation)) {
            sprintService.addIssueToSprint(issue.getId(), sprint.getId());
        }
        sprintService.addIssueToSprint(saveIssue(8).getId(), otherSprint.getId());
        sprintService.startSprint(sprint.getId());
        complete(finished);
        complete(finishedWithoutEstimation);
        sprintService.stopSprint(project.getId());

        getReport(sprint.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId").value(sprint.getId()))
                .andExpect(jsonPath("$.sprintName").value("Reported"))
                .andExpect(jsonPath("$.projectId").value(project.getId()))
                .andExpect(jsonPath("$.state").value("FINISHED"))
                .andExpect(jsonPath("$.startDate").isString())
                .andExpect(jsonPath("$.endDate").isString())
                .andExpect(jsonPath("$.unit").value("STORY_POINTS"))
                .andExpect(jsonPath("$.historyAvailable").value(true))
                .andExpect(jsonPath("$.initialIssueCount").value(4))
                .andExpect(jsonPath("$.completedIssueCount").value(2))
                .andExpect(jsonPath("$.incompleteIssueCount").value(2))
                .andExpect(jsonPath("$.velocity").value(5))
                .andExpect(jsonPath("$.incompletePoints").value(3));
    }

    @Test
    void plannedSprint_hasNoHistory() throws Exception {

        Sprint sprint = saveSprint("Planned");
        sprintService.addIssueToSprint(saveIssue(3).getId(), sprint.getId());

        getReport(sprint.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("PLANNED"))
                .andExpect(jsonPath("$.historyAvailable").value(false))
                .andExpect(jsonPath("$.endDate").value(nullValue()))
                .andExpect(jsonPath("$.initialIssueCount").value(nullValue()))
                .andExpect(jsonPath("$.completedIssueCount").value(0))
                .andExpect(jsonPath("$.incompleteIssueCount").value(1))
                .andExpect(jsonPath("$.velocity").value(0))
                .andExpect(jsonPath("$.incompletePoints").value(3));
    }

    @Test
    void emptyPlannedSprint_returnsZeroMetrics() throws Exception {

        Sprint sprint = saveSprint("Empty planned sprint");

        getReport(sprint.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId")
                        .value(sprint.getId()))
                .andExpect(jsonPath("$.projectId")
                        .value(project.getId()))
                .andExpect(jsonPath("$.state")
                        .value("PLANNED"))
                .andExpect(jsonPath("$.unit")
                        .value("STORY_POINTS"))
                .andExpect(jsonPath("$.historyAvailable")
                        .value(false))
                .andExpect(jsonPath("$.initialIssueCount")
                        .value(nullValue()))
                .andExpect(jsonPath("$.completedIssueCount")
                        .value(0))
                .andExpect(jsonPath("$.incompleteIssueCount")
                        .value(0))
                .andExpect(jsonPath("$.velocity")
                        .value(0))
                .andExpect(jsonPath("$.incompletePoints")
                        .value(0));
    }

    @Test
    void activeSprintWithoutEstimations_countsIssuesButNotPoints()
            throws Exception {

        Sprint sprint = saveSprint("Active without estimations");

        Issue completed = saveIssue(null);
        Issue incomplete = saveIssue(null);

        sprintService.addIssueToSprint(
                completed.getId(), sprint.getId());

        sprintService.addIssueToSprint(
                incomplete.getId(), sprint.getId());

        sprintService.startSprint(sprint.getId());

        complete(completed);

        getReport(sprint.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId")
                        .value(sprint.getId()))
                .andExpect(jsonPath("$.state")
                        .value("ACTIVE"))
                .andExpect(jsonPath("$.unit")
                        .value("STORY_POINTS"))
                .andExpect(jsonPath("$.historyAvailable")
                        .value(true))
                .andExpect(jsonPath("$.initialIssueCount")
                        .value(2))
                .andExpect(jsonPath("$.completedIssueCount")
                        .value(1))
                .andExpect(jsonPath("$.incompleteIssueCount")
                        .value(1))
                .andExpect(jsonPath("$.velocity")
                        .value(0))
                .andExpect(jsonPath("$.incompletePoints")
                        .value(0));
    }


    void missingSprint_returns404() throws Exception {

        getReport(Integer.MAX_VALUE)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("SPRINT_NOT_FOUND"))
                .andExpect(jsonPath("$.message").isString())
                .andExpect(jsonPath("$.timestamp").isString())
                .andExpect(jsonPath("$.path").value("/api/sprint/" + Integer.MAX_VALUE + "/report"))
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    void userOutsideTheProject_returns403() throws Exception {

        Sprint sprint = saveSprint("Secret");
        when(userService.getCurrentLoggedUser()).thenReturn(prepareAnotherUserMock());

        getReport(sprint.getId())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
                .andExpect(jsonPath("$.sprintName").doesNotExist());
    }

    /**
     * Writes and detaches everything first, so the report is read from the database.
     */
    private ResultActions getReport(Integer sprintId) throws Exception {
        entityManager.flush();
        entityManager.clear();
        return mvc.perform(get("/api/sprint/{sprintId}/report", sprintId));
    }

    private Sprint saveSprint(String name) {
        Sprint sprint = createSprintEntity(project, false);
        sprint.setName(name);
        return sprintRepository.save(sprint);
    }

    private Issue saveIssue(Integer estimation) {
        Issue issue = createIssueEntityWithIssueStatus(
                issueStatusRepository.findById(IssueStatusID.TO_DO.getStatusID()).orElseThrow());
        issue.setProjectID(project.getId());
        issue.setEstimation(estimation);
        return issueRepository.save(issue);
    }

    private void complete(Issue issue) {
        for (IssueStatusID status : List.of(IssueStatusID.IN_PROGRESS, IssueStatusID.CODE_REVIEW,
                IssueStatusID.IN_TESTS, IssueStatusID.DONE)) {
            issueService.changeIssueStatus(issue.getId(), status.getStatusID());
        }
    }
}
