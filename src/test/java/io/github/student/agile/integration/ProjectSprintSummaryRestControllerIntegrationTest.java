package io.github.student.agile.integration;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.exception.handler.ApiExceptionHandler;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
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

import java.time.ZonedDateTime;

import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static java.lang.Boolean.TRUE;
import static org.hamcrest.Matchers.hasSize;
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
class ProjectSprintSummaryRestControllerIntegrationTest {

    private static final String PROJECT_SPRINTS_SUMMARY_URL = "/api/projects/{id}/sprints/summary";
    private static final int NOT_EXISTING_PROJECT_ID = -1;
    private static final ZonedDateTime EARLIER_START = ZonedDateTime.parse("2026-01-05T09:00:00Z");
    private static final ZonedDateTime LATER_START = ZonedDateTime.parse("2026-01-19T09:00:00Z");

    @Autowired
    private MockMvc mvc;

    @MockBean
    private UserService userService;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Test
    @DisplayName("given project with active sprints, when requesting sprints summary, then 200 with sprints ordered from the earliest is returned")
    void shouldReturnSprintsOrderedFromEarliestWhenProjectHasActiveSprints() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        Sprint later = saveActiveSprint(project, LATER_START);
        Sprint earlier = saveActiveSprint(project, EARLIER_START);

        var response = mvc.perform(get(PROJECT_SPRINTS_SUMMARY_URL, project.getId()));

        response.andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id", is(earlier.getId())))
                .andExpect(jsonPath("$[1].id", is(later.getId())));
    }

    @Test
    @DisplayName("given sprints of two projects, when requesting sprints summary of one project, then sprints of the other project are not returned")
    void shouldNotReturnOtherProjectSprintsWhenAnotherProjectHasSprints() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        Project anotherProject = projectRepository.save(createProjectEntity());
        Sprint ownSprint = saveActiveSprint(project, EARLIER_START);
        saveActiveSprint(anotherProject, EARLIER_START);

        var response = mvc.perform(get(PROJECT_SPRINTS_SUMMARY_URL, project.getId()));

        response.andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(ownSprint.getId())));
    }

    @Test
    @DisplayName("given no project with given id, when requesting sprints summary, then 404 with readable error is returned")
    void shouldReturnNotFoundWithErrorMessageWhenProjectDoesNotExist() throws Exception {

        var response = mvc.perform(get(PROJECT_SPRINTS_SUMMARY_URL, NOT_EXISTING_PROJECT_ID));

        response.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.detail", is(PROJECT_DOES_NOT_EXISTS)));
    }

    private Sprint saveActiveSprint(Project project, ZonedDateTime startDate) {
        Sprint sprint = createSprintEntity(project, TRUE);
        sprint.setStartDate(startDate);
        return sprintRepository.save(sprint);
    }
}
