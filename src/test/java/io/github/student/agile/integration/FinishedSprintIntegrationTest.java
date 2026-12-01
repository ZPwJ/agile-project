package io.github.student.agile.integration;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.UserService;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.HashSet;
import java.util.Set;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntity;
import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithSprint;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createFinishedSprintEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_ALREADY_FINISHED;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A finished sprint is read-only: every modifying sprint endpoint returns 409 with a clear message.
 */
@Transactional
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = {TestConfiguration.class})
class FinishedSprintIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private IssueRepository issueRepository;

    @MockBean
    private UserService userService;

    private Project project;
    private Sprint finishedSprint;

    @BeforeEach
    void setUp() {
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
        project = projectRepository.save(createProjectEntity());
        finishedSprint = sprintRepository.save(createFinishedSprintEntity(project));
    }

    @Test
    @WithMockUser
    void startSprint_finishedSprint_returns409() throws Exception {
        Issue issue = issueRepository.save(createIssueEntityWithSprint(finishedSprint));
        finishedSprint.setSprintIssues(new HashSet<>(Set.of(issue)));
        sprintRepository.save(finishedSprint);

        expectSprintAlreadyFinished(mvc.perform(patch("/api/sprint/start/{id}", finishedSprint.getId())));
    }

    @Test
    @WithMockUser
    void updateSprint_finishedSprint_returns409() throws Exception {
        String body = """
                {"id": %d, "name": "Renamed finished sprint", "projectID": %d}
                """.formatted(finishedSprint.getId(), project.getId());

        expectSprintAlreadyFinished(mvc.perform(put("/api/sprint")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)));
    }

    @Test
    @WithMockUser
    void deleteSprint_finishedSprint_returns409() throws Exception {
        expectSprintAlreadyFinished(mvc.perform(delete("/api/sprint/{id}", finishedSprint.getId())));

        assertTrue(sprintRepository.existsById(finishedSprint.getId()));
    }

    @Test
    @WithMockUser
    void addIssueToSprint_finishedSprint_returns409() throws Exception {
        Integer issueID = issueRepository.save(createIssueEntity()).getId();

        expectSprintAlreadyFinished(mvc.perform(post("/api/sprint/{sprintID}/issue/{issueID}", finishedSprint.getId(), issueID)));
    }

    @Test
    @WithMockUser
    void deleteIssueFromSprint_finishedSprint_returns409() throws Exception {
        Issue issue = issueRepository.save(createIssueEntityWithSprint(finishedSprint));

        expectSprintAlreadyFinished(mvc.perform(delete("/api/sprint/{sprintID}/issue/delete/{issueID}", finishedSprint.getId(), issue.getId())));
    }

    private static void expectSprintAlreadyFinished(ResultActions result) throws Exception {
        result.andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.message", is(SPRINT_ALREADY_FINISHED)));
    }
}
