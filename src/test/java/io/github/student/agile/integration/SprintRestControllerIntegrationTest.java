package io.github.student.agile.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.exception.handler.ApiExceptionHandler;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.SprintDTO;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.UserService;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashSet;
import java.util.Set;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntityInProject;
import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithSprint;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.OTHER_SPRINT_NAME;
import static io.github.student.agile.builder.SprintBuilder.createSprint;
import static io.github.student.agile.builder.SprintBuilder.createFinishedSprintEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.FINISHED_SPRINT_IS_READ_ONLY;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_NOT_IN_SPRINT;
import static java.lang.Boolean.FALSE;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Import(ApiExceptionHandler.class)
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = {TestConfiguration.class})
class SprintRestControllerIntegrationTest {

    private static final String SPRINT_URL = "/api/sprint";
    private static final String SPRINT_BY_ID_URL = "/api/sprint/{id}";
    private static final String START_SPRINT_URL = "/api/sprint/start/{id}";
    private static final String ADD_ISSUE_TO_SPRINT_URL = "/api/sprint/{sprintID}/issue/{issueID}";
    private static final String REMOVE_ISSUE_FROM_SPRINT_URL = "/api/sprint/{sprintID}/issue/delete/{issueID}";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private UserService userService;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private IssueRepository issueRepository;

    private Project project;

    @BeforeEach
    void setUp() {
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
        project = projectRepository.save(createProjectEntity());
    }

    @Test
    @DisplayName("given a finished sprint, when a client tries to start it, then 409 with a readable error and no stack trace is returned")
    void shouldReturnConflictWhenFinishedSprintIsStarted() throws Exception {
        Sprint finishedSprint = sprintRepository.save(createFinishedSprintEntity(project));

        var response = mvc.perform(patch(START_SPRINT_URL, finishedSprint.getId()));

        response.andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.detail", is(FINISHED_SPRINT_IS_READ_ONLY)))
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    @DisplayName("given a finished sprint, when a client tries to update it, then 409 with a readable error and no stack trace is returned")
    void shouldReturnConflictWhenFinishedSprintIsUpdated() throws Exception {
        Sprint finishedSprint = sprintRepository.save(createFinishedSprintEntity(project));
        SprintDTO update = createSprint(project.getId());
        update.setId(finishedSprint.getId());
        update.setName(OTHER_SPRINT_NAME);

        var response = mvc.perform(put(SPRINT_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(update)));

        response.andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.detail", is(FINISHED_SPRINT_IS_READ_ONLY)))
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    @DisplayName("given a finished sprint, when a client tries to delete it, then 409 with a readable error and no stack trace is returned")
    void shouldReturnConflictWhenFinishedSprintIsDeleted() throws Exception {
        Sprint finishedSprint = sprintRepository.save(createFinishedSprintEntity(project));

        var response = mvc.perform(delete(SPRINT_BY_ID_URL, finishedSprint.getId()));

        response.andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.detail", is(FINISHED_SPRINT_IS_READ_ONLY)))
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    @DisplayName("given a finished sprint and an issue without sprint, when a client adds the issue to it, then 409 with a readable error and no stack trace is returned")
    void shouldReturnConflictWhenIssueIsAddedToFinishedSprint() throws Exception {
        Sprint finishedSprint = sprintRepository.save(createFinishedSprintEntity(project));
        Issue issue = issueRepository.save(createIssueEntityInProject(project));

        var response = mvc.perform(post(ADD_ISSUE_TO_SPRINT_URL, finishedSprint.getId(), issue.getId()));

        response.andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.detail", is(FINISHED_SPRINT_IS_READ_ONLY)))
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    @DisplayName("given a finished sprint with an issue, when a client removes the issue from it, then 409 with a readable error and no stack trace is returned")
    void shouldReturnConflictWhenIssueIsRemovedFromFinishedSprint() throws Exception {
        Sprint finishedSprint = givenFinishedSprintWithIssue();
        Issue issue = finishedSprint.getSprintIssues().iterator().next();

        var response = mvc.perform(delete(REMOVE_ISSUE_FROM_SPRINT_URL, finishedSprint.getId(), issue.getId()));

        response.andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.detail", is(FINISHED_SPRINT_IS_READ_ONLY)))
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    @DisplayName("given an issue assigned to sprint A, when a client removes it through sprint B, then 409 with a readable error and no stack trace is returned")
    void shouldReturnConflictWhenIssueIsRemovedThroughAnotherSprint() throws Exception {
        Sprint sprintA = givenSprintWithIssue();
        Sprint sprintB = sprintRepository.save(createSprintEntity(project, FALSE));
        Issue issue = sprintA.getSprintIssues().iterator().next();

        var response = mvc.perform(delete(REMOVE_ISSUE_FROM_SPRINT_URL, sprintB.getId(), issue.getId()));

        response.andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.detail", is(ISSUE_NOT_IN_SPRINT)))
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    private Sprint givenSprintWithIssue() {
        return withIssue(sprintRepository.save(createSprintEntity(project, FALSE)));
    }

    private Sprint givenFinishedSprintWithIssue() {
        return withIssue(sprintRepository.save(createFinishedSprintEntity(project)));
    }

    private Sprint withIssue(Sprint sprint) {
        Issue issue = issueRepository.save(createIssueEntityWithSprint(sprint));
        sprint.setSprintIssues(new HashSet<>(Set.of(issue)));
        return sprintRepository.save(sprint);
    }
}
