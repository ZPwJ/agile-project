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
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(classes = TestConfiguration.class)
@Transactional
class SprintBurndownIntegrationTest {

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
    void activeSprintWithCompletedAndScopeChangedIssues_returnsBurndownPoints() throws Exception {
        Sprint sprint = saveSprint("Active burndown");
        Sprint otherSprint = saveSprint("Other sprint");

        Issue completedIssue = saveIssue(5);
        Issue remainingIssue = saveIssue(3);
        Issue otherSprintIssue = saveIssue(8);

        sprintService.addIssueToSprint(completedIssue.getId(), sprint.getId());
        sprintService.addIssueToSprint(remainingIssue.getId(), sprint.getId());
        sprintService.addIssueToSprint(otherSprintIssue.getId(), otherSprint.getId());

        sprintService.startSprint(sprint.getId());
        complete(completedIssue);

        Issue addedDuringSprint = saveIssue(2);
        sprintService.addIssueToSprint(addedDuringSprint.getId(), sprint.getId());

        getBurndown(sprint.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId").value(sprint.getId()))
                .andExpect(jsonPath("$.unit").value("STORY_POINTS"))
                .andExpect(jsonPath("$.historyAvailable").value(true))
                .andExpect(jsonPath("$.points", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.points[0].timestamp").isString())
                .andExpect(jsonPath("$.points[0].remaining").value(greaterThanOrEqualTo(0)))
                .andExpect(jsonPath("$.points[?(@.remaining < 0)]").doesNotExist());
    }

    @Test
    void sprintWithoutEstimations_returnsZeroRemainingPoints() throws Exception {
        Sprint sprint = saveSprint("No estimation");
        Issue issueWithoutEstimation = saveIssue(null);
        sprintService.addIssueToSprint(issueWithoutEstimation.getId(), sprint.getId());
        sprintService.startSprint(sprint.getId());

        getBurndown(sprint.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId").value(sprint.getId()))
                .andExpect(jsonPath("$.unit").value("STORY_POINTS"))
                .andExpect(jsonPath("$.historyAvailable").value(true))
                .andExpect(jsonPath("$.points", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.points[*].remaining").value(org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.is(0))));
    }

    @Test
    void plannedSprint_hasNoHistory() throws Exception {
        Sprint sprint = saveSprint("Planned burndown");
        sprintService.addIssueToSprint(saveIssue(3).getId(), sprint.getId());

        getBurndown(sprint.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId").value(sprint.getId()))
                .andExpect(jsonPath("$.unit").value("STORY_POINTS"))
                .andExpect(jsonPath("$.historyAvailable").value(false))
                .andExpect(jsonPath("$.points", hasSize(0)));
    }

    @Test
    void missingSprint_returns404() throws Exception {
        getBurndown(Integer.MAX_VALUE)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("SPRINT_NOT_FOUND"))
                .andExpect(jsonPath("$.path").value("/api/sprint/" + Integer.MAX_VALUE + "/burndown"));
    }

    @Test
    void userOutsideProject_returns403() throws Exception {
        Sprint sprint = saveSprint("Forbidden burndown");
        when(userService.getCurrentLoggedUser()).thenReturn(prepareAnotherUserMock());

        getBurndown(sprint.getId())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    private ResultActions getBurndown(Integer sprintId) throws Exception {
        entityManager.flush();
        entityManager.clear();
        return mvc.perform(get("/api/sprint/{sprintId}/burndown", sprintId));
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