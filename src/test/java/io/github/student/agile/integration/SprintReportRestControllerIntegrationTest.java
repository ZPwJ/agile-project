package io.github.student.agile.integration;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.exception.handler.ApiExceptionHandler;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.UserService;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashSet;
import java.util.Set;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithIssueStatus;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.TO_DO;
import static java.lang.Boolean.TRUE;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Import(ApiExceptionHandler.class)
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = {TestConfiguration.class})
class SprintReportRestControllerIntegrationTest {

    private static final String SPRINT_REPORT_URL = "/api/sprints/{id}/report";
    private static final int NOT_EXISTING_SPRINT_ID = -1;

    @Autowired
    private MockMvc mvc;

    @MockBean
    private UserService userService;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private IssueRepository issueRepository;

    @Autowired
    private IssueStatusRepository issueStatusRepository;

    @Test
    @DisplayName("given sprint with done and unfinished issues, when requesting sprint report, then report with velocity is returned")
    void shouldReturnSprintReportWhenSprintExists() throws Exception {
        Sprint sprint = givenSprintWithDoneAndUnfinishedIssue();

        var response = mvc.perform(get(SPRINT_REPORT_URL, sprint.getId()));

        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId", is(sprint.getId())))
                .andExpect(jsonPath("$.completedIssues", is(1)))
                .andExpect(jsonPath("$.uncompletedIssues", is(1)))
                .andExpect(jsonPath("$.totalStoryPoints", is(26)))
                .andExpect(jsonPath("$.velocity", is(13)));
    }

    @Test
    @DisplayName("given no sprint with given id, when requesting sprint report, then 404 with readable error is returned")
    void shouldReturnNotFoundWithErrorMessageWhenSprintDoesNotExist() throws Exception {

        var response = mvc.perform(get(SPRINT_REPORT_URL, NOT_EXISTING_SPRINT_ID));

        response.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.detail", is(SPRINT_DOES_NOT_EXISTS)));
    }

    private Sprint givenSprintWithDoneAndUnfinishedIssue() {
        Project project = projectRepository.save(createProjectEntity());
        Sprint sprint = sprintRepository.save(createSprintEntity(project, TRUE));
        Set<Issue> issues = Set.of(
                issueInSprint(sprint, DONE.getStatusID()),
                issueInSprint(sprint, TO_DO.getStatusID()));
        sprint.setSprintIssues(new HashSet<>(issueRepository.saveAll(issues)));
        return sprint;
    }

    private Issue issueInSprint(Sprint sprint, Integer statusID) {
        Issue issue = createIssueEntityWithIssueStatus(issueStatusRepository.findById(statusID).orElseThrow());
        issue.setSprint(sprint);
        return issue;
    }
}
