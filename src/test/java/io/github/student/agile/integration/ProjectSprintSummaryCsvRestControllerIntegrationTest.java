package io.github.student.agile.integration;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.exception.handler.ApiExceptionHandler;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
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
import org.springframework.test.web.servlet.MockMvc;

import java.time.ZonedDateTime;

import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createFinishedSprintEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.builder.UserBuilder.prepareAnotherUserMock;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.INVALID_DATE_RANGE;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static java.lang.Boolean.TRUE;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.ACCEPT;
import static org.springframework.http.HttpHeaders.CONTENT_DISPOSITION;
import static org.springframework.http.HttpHeaders.CONTENT_TYPE;
import static org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Import(ApiExceptionHandler.class)
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = {TestConfiguration.class})
class ProjectSprintSummaryCsvRestControllerIntegrationTest {

    private static final String PROJECT_SPRINTS_SUMMARY_CSV_URL = "/api/projects/{id}/sprints/summary.csv";
    private static final String TEXT_CSV = "text/csv";
    private static final String TEXT_CSV_UTF8 = "text/csv;charset=UTF-8";
    private static final int NOT_EXISTING_PROJECT_ID = -1;
    private static final String HEADER_LINE =
            "projectId,sprintId,name,startDate,startedAt,endedAt,completedIssues,uncompletedIssues,velocity\r\n";
    private static final ZonedDateTime EARLIER_START = ZonedDateTime.parse("2026-01-05T09:00:00Z");
    private static final ZonedDateTime LATER_START = ZonedDateTime.parse("2026-01-19T09:00:00Z");
    private static final ZonedDateTime IN_RANGE_START = ZonedDateTime.parse("2026-02-10T09:00:00Z");
    private static final ZonedDateTime AFTER_RANGE_START = ZonedDateTime.parse("2026-03-10T09:00:00Z");
    private static final String FROM = "from";
    private static final String TO = "to";
    private static final String RANGE_FROM = "2026-02-01T00:00:00Z";
    private static final String RANGE_TO = "2026-02-28T23:59:59Z";

    @Autowired
    private MockMvc mvc;

    @MockBean
    private UserService userService;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @BeforeEach
    void setUp() {
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
    }

    @Test
    @DisplayName("given project with finished and active sprint, when requesting sprints summary csv, then rows of both sprints are returned from the earliest")
    void shouldReturnCsvRowsOrderedFromEarliestWhenProjectHasSprints() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        Sprint active = saveSprint(createSprintEntity(project, TRUE), LATER_START);
        Sprint finished = saveSprint(createFinishedSprintEntity(project), EARLIER_START);

        var response = mvc.perform(get(PROJECT_SPRINTS_SUMMARY_CSV_URL, project.getId()));

        response.andExpect(status().isOk())
                .andExpect(content().string(HEADER_LINE
                        + project.getId() + "," + finished.getId()
                        + ",Test sprint name,2026-01-05T09:00:00Z,2026-01-01T09:00:00Z,2026-01-14T17:00:00Z,0,0,0\r\n"
                        + project.getId() + "," + active.getId()
                        + ",Test sprint name,2026-01-19T09:00:00Z,,,0,0,0\r\n"));
    }

    @Test
    @DisplayName("given project with sprint, when requesting sprints summary csv, then response is a utf-8 csv attachment named after the project")
    void shouldReturnCsvAttachmentNamedAfterProjectWhenProjectExists() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        saveSprint(createSprintEntity(project, TRUE), EARLIER_START);

        var response = mvc.perform(get(PROJECT_SPRINTS_SUMMARY_CSV_URL, project.getId()));

        response.andExpect(status().isOk())
                .andExpect(header().string(CONTENT_TYPE, TEXT_CSV_UTF8))
                .andExpect(header().string(CONTENT_DISPOSITION,
                        "attachment; filename=\"sprint-summary-project-" + project.getId() + ".csv\""));
    }

    @Test
    @DisplayName("given sprints of two projects, when requesting sprints summary csv of one project, then sprints of the other project are not exported")
    void shouldNotExportOtherProjectSprintsWhenAnotherProjectHasSprints() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        Project anotherProject = projectRepository.save(createProjectEntity());
        Sprint ownSprint = saveSprint(createSprintEntity(project, TRUE), EARLIER_START);
        saveSprint(createSprintEntity(anotherProject, TRUE), EARLIER_START);

        var response = mvc.perform(get(PROJECT_SPRINTS_SUMMARY_CSV_URL, project.getId()));

        response.andExpect(status().isOk())
                .andExpect(content().string(HEADER_LINE
                        + project.getId() + "," + ownSprint.getId()
                        + ",Test sprint name,2026-01-05T09:00:00Z,,,0,0,0\r\n"));
    }

    @Test
    @DisplayName("given project without sprints, when requesting sprints summary csv, then only the header line is returned")
    void shouldReturnOnlyHeaderWhenProjectHasNoSprints() throws Exception {
        Project project = projectRepository.save(createProjectEntity());

        var response = mvc.perform(get(PROJECT_SPRINTS_SUMMARY_CSV_URL, project.getId()));

        response.andExpect(status().isOk())
                .andExpect(content().string(HEADER_LINE));
    }

    @Test
    @DisplayName("given sprints inside and outside the date range in two projects, when requesting sprints summary csv in the range, then only the matching sprint of the project is exported")
    void shouldExportOnlyProjectSprintsOverlappingRangeWhenDateRangeIsGiven() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        Project anotherProject = projectRepository.save(createProjectEntity());
        saveSprint(createFinishedSprintEntity(project), EARLIER_START);
        Sprint inRange = saveSprint(createSprintEntity(project, TRUE), IN_RANGE_START);
        saveSprint(createSprintEntity(project, TRUE), AFTER_RANGE_START);
        saveSprint(createSprintEntity(anotherProject, TRUE), IN_RANGE_START);

        var response = mvc.perform(get(PROJECT_SPRINTS_SUMMARY_CSV_URL, project.getId())
                .param(FROM, RANGE_FROM)
                .param(TO, RANGE_TO));

        response.andExpect(status().isOk())
                .andExpect(header().string(CONTENT_TYPE, TEXT_CSV_UTF8))
                .andExpect(content().string(HEADER_LINE
                        + project.getId() + "," + inRange.getId()
                        + ",Test sprint name,2026-02-10T09:00:00Z,,,0,0,0\r\n"));
    }

    @Test
    @DisplayName("given no sprint overlapping the date range, when requesting sprints summary csv in the range, then only the header line is returned")
    void shouldReturnOnlyHeaderWhenNoSprintOverlapsRange() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        saveSprint(createSprintEntity(project, TRUE), AFTER_RANGE_START);

        var response = mvc.perform(get(PROJECT_SPRINTS_SUMMARY_CSV_URL, project.getId())
                .param(FROM, RANGE_FROM)
                .param(TO, RANGE_TO));

        response.andExpect(status().isOk())
                .andExpect(content().string(HEADER_LINE));
    }

    @Test
    @DisplayName("given from date later than to date, when requesting sprints summary csv, then 400 with readable json error is returned")
    void shouldReturnBadRequestWithJsonErrorWhenFromIsLaterThanTo() throws Exception {
        Project project = projectRepository.save(createProjectEntity());

        var response = mvc.perform(get(PROJECT_SPRINTS_SUMMARY_CSV_URL, project.getId())
                .header(ACCEPT, TEXT_CSV)
                .param(FROM, RANGE_TO)
                .param(TO, RANGE_FROM));

        response.andExpect(status().isBadRequest())
                .andExpect(content().contentType(APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.detail", is(INVALID_DATE_RANGE)));
    }

    @Test
    @DisplayName("given no project with given id and client accepting csv, when requesting sprints summary csv, then 404 with readable json error is returned")
    void shouldReturnNotFoundWithJsonErrorWhenProjectDoesNotExistAndClientAcceptsCsv() throws Exception {

        var response = mvc.perform(get(PROJECT_SPRINTS_SUMMARY_CSV_URL, NOT_EXISTING_PROJECT_ID).header(ACCEPT, TEXT_CSV));

        response.andExpect(status().isNotFound())
                .andExpect(content().contentType(APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.detail", is(PROJECT_DOES_NOT_EXISTS)));
    }

    @Test
    @DisplayName("given user outside project, when requesting sprints summary csv, then 404 with readable json error is returned and no csv is exported")
    void shouldReturnNotFoundWithJsonErrorWhenUserIsNotProjectMember() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        saveSprint(createSprintEntity(project, TRUE), EARLIER_START);
        when(userService.getCurrentLoggedUser()).thenReturn(prepareAnotherUserMock());

        var response = mvc.perform(get(PROJECT_SPRINTS_SUMMARY_CSV_URL, project.getId()).header(ACCEPT, TEXT_CSV));

        response.andExpect(status().isNotFound())
                .andExpect(content().contentType(APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail", is(PROJECT_DOES_NOT_EXISTS)));
    }

    private Sprint saveSprint(Sprint sprint, ZonedDateTime startDate) {
        sprint.setStartDate(startDate);
        return sprintRepository.save(sprint);
    }
}
