package io.github.student.agile.integration;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.exception.handler.ApiExceptionHandler;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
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
import java.util.List;

import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.SprintIssueEventBuilder.createSprintIssueEvent;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMPLETED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.SCOPE_AT_START;
import static java.lang.Boolean.FALSE;
import static java.lang.Boolean.TRUE;
import static org.hamcrest.Matchers.contains;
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
class SprintChartRestControllerIntegrationTest {

    private static final String BURNDOWN_URL = "/api/sprints/{id}/burndown";
    private static final String BURNUP_URL = "/api/sprints/{id}/burnup";
    private static final int NOT_EXISTING_SPRINT_ID = -1;
    private static final ZonedDateTime STARTED_AT = ZonedDateTime.parse("2026-01-01T09:00:00Z");
    private static final ZonedDateTime ENDED_AT = ZonedDateTime.parse("2026-01-03T17:00:00Z");

    @Autowired
    private MockMvc mvc;

    @MockBean
    private UserService userService;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private SprintIssueEventRepository sprintIssueEventRepository;

    @Test
    @DisplayName("given finished sprint with recorded events, when requesting burndown chart, then remaining story points per day are returned")
    void shouldReturnBurndownChartWhenSprintHasEvents() throws Exception {
        Sprint sprint = givenFinishedSprintWithEvents();

        var response = mvc.perform(get(BURNDOWN_URL, sprint.getId()));

        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId", is(sprint.getId())))
                .andExpect(jsonPath("$.unit", is("STORY_POINTS")))
                .andExpect(jsonPath("$.historyAvailable", is(true)))
                .andExpect(jsonPath("$.points[*].date", contains("2026-01-01", "2026-01-02", "2026-01-03")))
                .andExpect(jsonPath("$.points[*].remaining", contains(8, 6, 3)));
    }

    @Test
    @DisplayName("given finished sprint with recorded events, when requesting burnup chart, then completed work and total scope per day are returned")
    void shouldReturnBurnupChartWhenSprintHasEvents() throws Exception {
        Sprint sprint = givenFinishedSprintWithEvents();

        var response = mvc.perform(get(BURNUP_URL, sprint.getId()));

        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.unit", is("STORY_POINTS")))
                .andExpect(jsonPath("$.points[*].completed", contains(0, 5, 8)))
                .andExpect(jsonPath("$.points[*].totalScope", contains(8, 11, 11)));
    }

    @Test
    @DisplayName("given finished sprint without recorded events, when requesting burnup chart, then history is marked as unavailable")
    void shouldMarkHistoryAsUnavailableWhenSprintHasNoEvents() throws Exception {
        Sprint sprint = givenFinishedSprint();

        var response = mvc.perform(get(BURNUP_URL, sprint.getId()));

        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.historyAvailable", is(false)))
                .andExpect(jsonPath("$.points[*].totalScope", contains(0, 0, 0)));
    }

    @Test
    @DisplayName("given no sprint with given id, when requesting burndown chart, then 404 with readable error is returned")
    void shouldReturnNotFoundWhenRequestingBurndownOfNonExistentSprint() throws Exception {

        var response = mvc.perform(get(BURNDOWN_URL, NOT_EXISTING_SPRINT_ID));

        response.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.detail", is(SPRINT_DOES_NOT_EXISTS)));
    }

    @Test
    @DisplayName("given no sprint with given id, when requesting burnup chart, then 404 with readable error is returned")
    void shouldReturnNotFoundWhenRequestingBurnupOfNonExistentSprint() throws Exception {

        var response = mvc.perform(get(BURNUP_URL, NOT_EXISTING_SPRINT_ID));

        response.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.detail", is(SPRINT_DOES_NOT_EXISTS)));
    }

    private Sprint givenFinishedSprintWithEvents() {
        Sprint sprint = givenFinishedSprint();
        sprintIssueEventRepository.saveAll(List.of(
                createSprintIssueEvent(sprint.getId(), 1, SCOPE_AT_START, 5, STARTED_AT),
                createSprintIssueEvent(sprint.getId(), 2, SCOPE_AT_START, 3, STARTED_AT),
                createSprintIssueEvent(sprint.getId(), 1, COMPLETED, 5, STARTED_AT.plusDays(1)),
                createSprintIssueEvent(sprint.getId(), 3, ADDED, 3, STARTED_AT.plusDays(1)),
                createSprintIssueEvent(sprint.getId(), 3, COMPLETED, 3, STARTED_AT.plusDays(2))));
        return sprint;
    }

    private Sprint givenFinishedSprint() {
        Project project = projectRepository.save(createProjectEntity());
        Sprint sprint = createSprintEntity(project, FALSE);
        sprint.setIsDone(TRUE);
        sprint.setStartedAt(STARTED_AT);
        sprint.setEndedAt(ENDED_AT);
        return sprintRepository.save(sprint);
    }
}
