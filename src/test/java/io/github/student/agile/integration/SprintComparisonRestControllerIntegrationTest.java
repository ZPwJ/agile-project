package io.github.student.agile.integration;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.domain.dictionary.SprintEventType;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.UserService;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.ZonedDateTime;
import java.util.HashSet;

import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.INVALID_DATE_PARAMETER;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DATE_RANGE_INVALID;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.TO_DO;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.COMPLETED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.SCOPE_AT_START;
import static java.lang.Boolean.FALSE;
import static java.lang.Boolean.TRUE;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@code GET /api/analytics/projects/{projectId}/sprints} and its CSV export ({@code .../sprints/export.csv}) end to end: real service, metrics calculator,
 * repositories (H2) and {@code ApiExceptionHandler}. Data is created directly through the repositories.
 */
@Transactional
@EnableJpaAuditing
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = {TestConfiguration.class})
class SprintComparisonRestControllerIntegrationTest {

    private static final String URL = "/api/analytics/projects/{projectId}/sprints";
    private static final String EXPORT_URL = "/api/analytics/projects/{projectId}/sprints/export.csv";
    private static final int NON_EXISTING_ID = 999_999;
    private static final ZonedDateTime DAY_1 = ZonedDateTime.parse("2026-11-02T09:00:00Z");
    private static final ZonedDateTime DAY_2 = ZonedDateTime.parse("2026-11-16T17:30:00Z");
    private static final ZonedDateTime DAY_3 = ZonedDateTime.parse("2026-11-30T09:00:00Z");

    @Autowired
    private MockMvc mvc;

    @MockBean
    private UserService userService;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private SprintIssueEventRepository eventRepository;

    @Autowired
    private IssueRepository issueRepository;

    @Autowired
    private IssueStatusRepository issueStatusRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    @WithMockUser
    void projectWithSprints_returns200WithStartedSprintsOfThisProjectOnly_oldestSprintFirst() throws Exception {
        // given: sprints are saved in the reverse of the expected order, so ids do not decide
        Project project = projectRepository.save(createProjectEntity());

        // not started, planned: one current TO_DO issue (3 SP), no history; must not appear
        Sprint planned = sprintRepository.save(sprint(project, "Sprint 3", null, DAY_3, null, FALSE, FALSE));
        issueRepository.save(Issue.builder()
                .name("Planned issue")
                .estimation(3)
                .sprint(planned)
                .issueStatus(issueStatusRepository.getReferenceById(TO_DO.getStatusID()))
                .build());

        // active: A (8 SP) at start and completed, B (no estimation) added later
        Sprint active = sprintRepository.save(sprint(project, "Sprint 2", DAY_2, DAY_2, null, TRUE, FALSE));
        event(active, 21, SCOPE_AT_START, 8, DAY_2);
        event(active, 22, ADDED, null, DAY_2.plusHours(1));
        event(active, 21, COMPLETED, 8, DAY_2.plusDays(1));

        // finished: A (3 SP) and B (2 SP) completed, C (5 SP) not; issues were unassigned on stop
        Sprint finished = sprintRepository.save(sprint(project, "Sprint 1", DAY_1, DAY_1, DAY_2, FALSE, TRUE));
        event(finished, 11, SCOPE_AT_START, 3, DAY_1);
        event(finished, 12, SCOPE_AT_START, 2, DAY_1);
        event(finished, 13, SCOPE_AT_START, 5, DAY_1);
        event(finished, 11, COMPLETED, 3, DAY_1.plusDays(3));
        event(finished, 12, COMPLETED, 2, DAY_1.plusDays(5));

        // another project with an even older sprint: must not appear
        Project otherProject = projectRepository.save(createProjectEntity());
        Sprint foreign = sprintRepository.save(sprint(otherProject, "Foreign sprint",
                DAY_1.minusDays(30), null, DAY_1.minusDays(16), FALSE, TRUE));
        event(foreign, 99, SCOPE_AT_START, 13, DAY_1.minusDays(30));

        entityManager.flush();
        entityManager.clear();

        // when / then
        mvc.perform(get(URL, project.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].sprintId", contains(finished.getId(), active.getId())))
                .andExpect(jsonPath("$[*].projectId", contains(project.getId(), project.getId())))

                .andExpect(jsonPath("$[0].sprintName", is("Sprint 1")))
                .andExpect(jsonPath("$[0].startDate", is("2026-11-02T09:00:00Z")))
                .andExpect(jsonPath("$[0].endDate", is("2026-11-16T17:30:00Z")))
                .andExpect(jsonPath("$[0].completedIssueCount", is(2)))
                .andExpect(jsonPath("$[0].uncompletedIssueCount", is(1)))
                .andExpect(jsonPath("$[0].velocity", is(5)))

                .andExpect(jsonPath("$[1].sprintName", is("Sprint 2")))
                .andExpect(jsonPath("$[1].startDate", is("2026-11-16T17:30:00Z")))
                .andExpect(jsonPath("$[1].endDate", nullValue()))
                .andExpect(jsonPath("$[1].completedIssueCount", is(1)))
                .andExpect(jsonPath("$[1].uncompletedIssueCount", is(1)))
                .andExpect(jsonPath("$[1].velocity", is(8)));
    }

    @Test
    @WithMockUser
    void projectWithoutSprints_returns200WithEmptyList() throws Exception {
        Project project = projectRepository.save(createProjectEntity());

        mvc.perform(get(URL, project.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    @WithMockUser
    void projectWithNotStartedSprintsOnly_returns200WithEmptyList() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        sprintRepository.save(sprint(project, "Planned", null, DAY_3, null, FALSE, FALSE));
        sprintRepository.save(sprint(project, "Not planned", null, null, null, FALSE, FALSE));
        entityManager.flush();
        entityManager.clear();

        mvc.perform(get(URL, project.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    @WithMockUser
    void nonExistingProject_returns404() throws Exception {
        mvc.perform(get(URL, NON_EXISTING_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.error", is("Not Found")))
                .andExpect(jsonPath("$.message", is(PROJECT_DOES_NOT_EXISTS)))
                .andExpect(jsonPath("$.path", is("/api/analytics/projects/" + NON_EXISTING_ID + "/sprints")));
    }

    @Test
    @WithMockUser
    void nonNumericProjectId_returns400() throws Exception {
        mvc.perform(get(URL, "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.error", is("Bad Request")))
                .andExpect(jsonPath("$.path", is("/api/analytics/projects/abc/sprints")));
    }

    // --- date filter (WF-6): range 2026-11-10 – 2026-11-20, see dateFilterFixture ---

    @Test
    @WithMockUser
    void dateRange_returns200WithOverlappingStartedSprintsOfThisProjectOnly_oldestSprintFirst() throws Exception {
        DateFilterFixture fixture = dateFilterFixture();

        mvc.perform(get(URL, fixture.project().getId()).param("from", "2026-11-10").param("to", "2026-11-20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].sprintId",
                        contains(fixture.endsOnFrom().getId(), fixture.startsOnTo().getId())))
                .andExpect(jsonPath("$[*].projectId", contains(fixture.project().getId(), fixture.project().getId())))
                // metrics are still calculated for the included sprints
                .andExpect(jsonPath("$[0].completedIssueCount", is(1)))
                .andExpect(jsonPath("$[0].uncompletedIssueCount", is(1)))
                .andExpect(jsonPath("$[0].velocity", is(3)));
    }

    @Test
    @WithMockUser
    void withoutDateRange_returnsAllStartedSprints_asBefore() throws Exception {
        DateFilterFixture fixture = dateFilterFixture();

        mvc.perform(get(URL, fixture.project().getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].sprintId", contains(fixture.endedBeforeFrom().getId(),
                        fixture.endsOnFrom().getId(), fixture.startsOnTo().getId(), fixture.startsAfterTo().getId())));
    }

    @Test
    @WithMockUser
    void oneDayRange_returnsSprintsOverlappingThatDay() throws Exception {
        DateFilterFixture fixture = dateFilterFixture();

        mvc.perform(get(URL, fixture.project().getId()).param("from", "2026-11-20").param("to", "2026-11-20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].sprintId", contains(fixture.startsOnTo().getId())));
    }

    @Test
    @WithMockUser
    void onlyFrom_returnsSprintsEndingOnOrAfterFrom_includingOngoing() throws Exception {
        DateFilterFixture fixture = dateFilterFixture();

        mvc.perform(get(URL, fixture.project().getId()).param("from", "2026-11-10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].sprintId", contains(fixture.endsOnFrom().getId(),
                        fixture.startsOnTo().getId(), fixture.startsAfterTo().getId())));
    }

    @Test
    @WithMockUser
    void sprintsOfAnotherProjectInRange_areNotReturned() throws Exception {
        // the other project of the fixture has a sprint covering the whole range; this project has none in it
        dateFilterFixture();
        Project emptyProject = projectRepository.save(createProjectEntity());
        sprintRepository.save(sprint(emptyProject, "Old", DAY_1.minusDays(60), null, DAY_1.minusDays(46), FALSE, TRUE));
        entityManager.flush();
        entityManager.clear();

        mvc.perform(get(URL, emptyProject.getId()).param("from", "2026-11-10").param("to", "2026-11-20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"01.11.2026", "2026-02-30", "2026-11-01T00:00:00Z", "abc"})
    @WithMockUser
    void invalidDateFormat_returns400WithParameterAndExpectedFormat(String invalidDate) throws Exception {
        Project project = projectRepository.save(createProjectEntity());

        mvc.perform(get(URL, project.getId()).param("from", invalidDate))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.error", is("Bad Request")))
                .andExpect(jsonPath("$.message", is("Parameter 'from' must be a date in format YYYY-MM-DD")))
                .andExpect(jsonPath("$.path", is("/api/analytics/projects/" + project.getId() + "/sprints")));
    }

    @Test
    @WithMockUser
    void fromAfterTo_returns400() throws Exception {
        Project project = projectRepository.save(createProjectEntity());

        mvc.perform(get(URL, project.getId()).param("from", "2026-11-21").param("to", "2026-11-20"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.error", is("Bad Request")))
                .andExpect(jsonPath("$.message", is(SPRINT_DATE_RANGE_INVALID)))
                .andExpect(jsonPath("$.path", is("/api/analytics/projects/" + project.getId() + "/sprints")));
    }

    @Test
    @WithMockUser
    void nonExistingProject_withDateRange_returns404() throws Exception {
        mvc.perform(get(URL, NON_EXISTING_ID).param("from", "2026-11-10").param("to", "2026-11-20"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.message", is(PROJECT_DOES_NOT_EXISTS)));
    }

    // --- CSV export (WF-7) ---

    @Test
    @WithMockUser
    void export_projectWithSprints_returnsCsvFileWithTheSameRowsAsComparison() throws Exception {
        // given: a finished sprint with history and a planned one that must not appear
        Project project = projectRepository.save(createProjectEntity());
        sprintRepository.save(sprint(project, "Planned", null, DAY_3, null, FALSE, FALSE));
        Sprint finished = sprintRepository.save(sprint(project, "Sprint 1, login", DAY_1, DAY_1, DAY_2, FALSE, TRUE));
        event(finished, 11, SCOPE_AT_START, 3, DAY_1);
        event(finished, 12, SCOPE_AT_START, 5, DAY_1);
        event(finished, 11, COMPLETED, 3, DAY_1.plusDays(3));
        entityManager.flush();
        entityManager.clear();

        String expected = "\uFEFF"
                + "projectId,sprintId,sprintName,startDate,endDate,completedIssueCount,uncompletedIssueCount,velocity\r\n"
                + project.getId() + "," + finished.getId()
                + ",\"Sprint 1, login\",2026-11-02T09:00:00Z,2026-11-16T17:30:00Z,1,1,3\r\n";

        // when / then
        mvc.perform(get(EXPORT_URL, project.getId()))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"sprint-comparison-project-" + project.getId() + ".csv\""))
                .andExpect(content().bytes(expected.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    @WithMockUser
    void export_projectWithoutStartedSprints_returnsHeaderOnly() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        sprintRepository.save(sprint(project, "Planned", null, DAY_3, null, FALSE, FALSE));
        entityManager.flush();
        entityManager.clear();

        String expected = "\uFEFF"
                + "projectId,sprintId,sprintName,startDate,endDate,completedIssueCount,uncompletedIssueCount,velocity\r\n";

        mvc.perform(get(EXPORT_URL, project.getId()))
                .andExpect(status().isOk())
                .andExpect(content().bytes(expected.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    @WithMockUser
    void export_withDateRange_returnsTheSameFilteredRowsAsComparison() throws Exception {
        DateFilterFixture fixture = dateFilterFixture();
        int projectId = fixture.project().getId();

        String expected = "\uFEFF"
                + "projectId,sprintId,sprintName,startDate,endDate,completedIssueCount,uncompletedIssueCount,velocity\r\n"
                + projectId + "," + fixture.endsOnFrom().getId()
                + ",Ends on from,2026-10-27T09:00:00Z,2026-11-10T08:00:00Z,1,1,3\r\n"
                + projectId + "," + fixture.startsOnTo().getId()
                + ",Starts on to,2026-11-20T15:00:00Z,2026-11-27T17:00:00Z,0,0,0\r\n";

        mvc.perform(get(EXPORT_URL, projectId).param("from", "2026-11-10").param("to", "2026-11-20"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"sprint-comparison-project-"
                        + projectId + "-from-2026-11-10-to-2026-11-20.csv\""))
                .andExpect(content().bytes(expected.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    @WithMockUser
    void export_fromAfterTo_returns400Json() throws Exception {
        Project project = projectRepository.save(createProjectEntity());

        mvc.perform(get(EXPORT_URL, project.getId()).param("from", "2026-11-21").param("to", "2026-11-20"))
                .andExpect(status().isBadRequest())
                .andExpect(header().doesNotExist(HttpHeaders.CONTENT_DISPOSITION))
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", is(SPRINT_DATE_RANGE_INVALID)))
                .andExpect(jsonPath("$.path", is("/api/analytics/projects/" + project.getId() + "/sprints/export.csv")));
    }

    @Test
    @WithMockUser
    void export_invalidDate_returns400() throws Exception {
        Project project = projectRepository.save(createProjectEntity());

        mvc.perform(get(EXPORT_URL, project.getId()).param("from", "2026-02-30"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.error", is("Bad Request")))
                .andExpect(jsonPath("$.message", is(INVALID_DATE_PARAMETER.formatted("from"))));
    }

    @Test
    @WithMockUser
    void export_nonExistingProject_returns404() throws Exception {
        mvc.perform(get(EXPORT_URL, NON_EXISTING_ID))
                .andExpect(status().isNotFound())
                .andExpect(header().doesNotExist(HttpHeaders.CONTENT_DISPOSITION))
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.message", is(PROJECT_DOES_NOT_EXISTS)))
                .andExpect(jsonPath("$.path", is("/api/analytics/projects/" + NON_EXISTING_ID + "/sprints/export.csv")));
    }

    @Test
    @WithMockUser
    void export_nonExistingProject_withAcceptTextCsv_returns404Json() throws Exception {
        mvc.perform(get(EXPORT_URL, NON_EXISTING_ID).accept("text/csv"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(header().doesNotExist(HttpHeaders.CONTENT_DISPOSITION))
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.message", is(PROJECT_DOES_NOT_EXISTS)));
    }

    /**
     * Sprints of one project around the range 2026-11-10 – 2026-11-20, saved in a random order, and a sprint
     * of another project covering the whole range.
     */
    private DateFilterFixture dateFilterFixture() {
        Project project = projectRepository.save(createProjectEntity());
        Sprint startsAfterTo = sprintRepository.save(sprint(project, "Starts after to",
                at("2026-11-21T09:00:00Z"), null, null, TRUE, FALSE));
        sprintRepository.save(sprint(project, "Not started", null, at("2026-11-12T09:00:00Z"), null, FALSE, FALSE));
        Sprint startsOnTo = sprintRepository.save(sprint(project, "Starts on to",
                at("2026-11-20T15:00:00Z"), null, at("2026-11-27T17:00:00Z"), FALSE, TRUE));
        Sprint endedBeforeFrom = sprintRepository.save(sprint(project, "Ended before from",
                at("2026-10-20T09:00:00Z"), null, at("2026-11-09T23:59:00Z"), FALSE, TRUE));
        Sprint endsOnFrom = sprintRepository.save(sprint(project, "Ends on from",
                at("2026-10-27T09:00:00Z"), null, at("2026-11-10T08:00:00Z"), FALSE, TRUE));
        event(endsOnFrom, 11, SCOPE_AT_START, 3, at("2026-10-27T09:00:00Z"));
        event(endsOnFrom, 12, SCOPE_AT_START, 5, at("2026-10-27T09:00:00Z"));
        event(endsOnFrom, 11, COMPLETED, 3, at("2026-11-03T10:00:00Z"));

        Project otherProject = projectRepository.save(createProjectEntity());
        sprintRepository.save(sprint(otherProject, "Foreign sprint",
                at("2026-11-01T09:00:00Z"), null, at("2026-11-30T17:00:00Z"), FALSE, TRUE));

        entityManager.flush();
        entityManager.clear();
        return new DateFilterFixture(project, endedBeforeFrom, endsOnFrom, startsOnTo, startsAfterTo);
    }

    private record DateFilterFixture(Project project, Sprint endedBeforeFrom, Sprint endsOnFrom, Sprint startsOnTo,
                                     Sprint startsAfterTo) {
    }

    private static ZonedDateTime at(String isoDateTime) {
        return ZonedDateTime.parse(isoDateTime);
    }

    private static Sprint sprint(Project project, String name, ZonedDateTime startedAt, ZonedDateTime startDate,
                                 ZonedDateTime endDate, Boolean active, Boolean done) {
        return Sprint.builder()
                .name(name)
                .project(project)
                .startedAt(startedAt)
                .startDate(startDate)
                .endDate(endDate)
                .active(active)
                .isDone(done)
                .sprintIssues(new HashSet<>())
                .build();
    }

    private void event(Sprint sprint, int issueId, SprintEventType type, Integer estimation, ZonedDateTime occurredAt) {
        eventRepository.save(SprintIssueEvent.builder()
                .sprint(sprint)
                .issueId(issueId)
                .eventType(type)
                .estimation(estimation)
                .occurredAt(occurredAt)
                .build());
    }
}
