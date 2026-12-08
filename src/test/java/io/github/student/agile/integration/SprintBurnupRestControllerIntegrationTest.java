package io.github.student.agile.integration;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.exception.ApiExceptionHandler;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueStatus;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueSnapshot;
import io.github.student.agile.resource.domain.SprintScopeEvent;
import io.github.student.agile.resource.domain.dictionary.SprintScopeEventType;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintIssueSnapshotRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.repository.SprintScopeEventRepository;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.ZonedDateTime;
import java.util.HashSet;

import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.SprintScopeEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintScopeEventType.START;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = TestConfiguration.class)
@Import(ApiExceptionHandler.class)
class SprintBurnupRestControllerIntegrationTest {

    private static final String BASE_URL = "/api/analytics/sprints";
    private static final String SPRINT_START = "2026-12-01T09:00:00Z";
    private static final String SPRINT_END = "2026-12-03T12:00:00Z";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private IssueRepository issueRepository;

    @Autowired
    private IssueStatusRepository issueStatusRepository;

    @Autowired
    private SprintIssueSnapshotRepository sprintIssueSnapshotRepository;

    @Autowired
    private SprintScopeEventRepository sprintScopeEventRepository;

    private Project project;

    @BeforeEach
    void setUp() {
        project = projectRepository.save(Project.builder()
                .name("Burnup project")
                .description("Integration test project")
                .sprints(new HashSet<>())
                .build());
    }

    @Test
    void getBurnupReturnsPointsForFinishedSprint() throws Exception {
        Sprint sprint = createSprint("Finished sprint", true);
        saveSnapshot(sprint, 101, 5, true, "2026-12-02T10:00:00Z");
        saveSnapshot(sprint, 102, 3, false, null);
        saveScopeEvent(sprint, 101, START, 5, SPRINT_START);
        saveScopeEvent(sprint, 102, START, 3, SPRINT_START);

        mvc.perform(get(BASE_URL + "/{sprintId}/burnup", sprint.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId", is(sprint.getId())))
                .andExpect(jsonPath("$.unit", is("STORY_POINTS")))
                .andExpect(jsonPath("$.scopeHistoryAvailable", is(true)))
                .andExpect(jsonPath("$.points", hasSize(4)))
                .andExpect(jsonPath("$.points[0].timestamp", notNullValue()))
                .andExpect(jsonPath("$.points[*].completedWork", contains(0, 0, 5, 5)))
                .andExpect(jsonPath("$.points[*].totalScope", contains(8, 8, 8, 8)));
    }

    @Test
    void getBurnupReflectsScopeAddedDuringSprint() throws Exception {
        Sprint sprint = createSprint("Sprint with added scope", true);
        saveSnapshot(sprint, 101, 5, false, null);
        saveSnapshot(sprint, 103, 8, false, null);
        saveScopeEvent(sprint, 101, START, 5, SPRINT_START);
        saveScopeEvent(sprint, 103, ADDED, 8, "2026-12-02T10:00:00Z");

        mvc.perform(get(BASE_URL + "/{sprintId}/burnup", sprint.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.points[*].totalScope", contains(5, 5, 13, 13)))
                .andExpect(jsonPath("$.points[*].completedWork", contains(0, 0, 0, 0)));
    }

    @Test
    void getBurnupReturnsConstantScopeWhenSprintHasNoScopeEvents() throws Exception {
        Sprint sprint = createSprint("Sprint without history", true);
        saveSnapshot(sprint, 101, 5, true, "2026-12-02T10:00:00Z");
        saveSnapshot(sprint, 102, 3, false, null);

        mvc.perform(get(BASE_URL + "/{sprintId}/burnup", sprint.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scopeHistoryAvailable", is(false)))
                .andExpect(jsonPath("$.points[*].totalScope", contains(8, 8, 8, 8)))
                .andExpect(jsonPath("$.points[*].completedWork", contains(0, 0, 5, 5)));
    }

    @Test
    void getBurnupDoesNotMixDataFromOtherSprints() throws Exception {
        Sprint sprint = createSprint("Main sprint", true);
        saveSnapshot(sprint, 101, 5, true, "2026-12-02T10:00:00Z");
        saveSnapshot(sprint, 102, 3, false, null);
        saveScopeEvent(sprint, 101, START, 5, SPRINT_START);
        saveScopeEvent(sprint, 102, START, 3, SPRINT_START);

        Sprint otherSprint = createSprint("Other sprint", true);
        saveSnapshot(otherSprint, 201, 100, true, "2026-12-02T10:00:00Z");
        saveScopeEvent(otherSprint, 201, START, 100, SPRINT_START);

        mvc.perform(get(BASE_URL + "/{sprintId}/burnup", sprint.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.points[*].totalScope", contains(8, 8, 8, 8)))
                .andExpect(jsonPath("$.points[*].completedWork", contains(0, 0, 5, 5)));
    }

    @Test
    void getBurnupUsesCurrentIssuesForUnfinishedSprint() throws Exception {
        Sprint sprint = createSprint("Active sprint", false);
        IssueStatus done = issueStatusRepository.findById(DONE.getStatusID()).orElseThrow();
        issueRepository.save(Issue.builder()
                .name("Completed task")
                .estimation(5)
                .issueStatus(done)
                .completedAt(ZonedDateTime.parse("2026-12-02T10:00:00Z"))
                .sprint(sprint)
                .build());
        saveScopeEvent(sprint, 1, START, 5, SPRINT_START);

        mvc.perform(get(BASE_URL + "/{sprintId}/burnup", sprint.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scopeHistoryAvailable", is(true)))
                .andExpect(jsonPath("$.points[0].totalScope", is(5)))
                .andExpect(jsonPath("$.points[0].completedWork", is(0)));
    }

    @Test
    void getBurnupReturnsNotFoundForUnknownSprint() throws Exception {
        mvc.perform(get(BASE_URL + "/{sprintId}/burnup", 999999)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error", is("SPRINT_NOT_FOUND")))
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    void getBurnupReturnsBadRequestForNonNumericSprintId() throws Exception {
        mvc.perform(get(BASE_URL + "/{sprintId}/burnup", "invalid")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getBurnupReturnsConflictWhenFinishedSprintHasNoSnapshot() throws Exception {
        Sprint sprint = createSprint("Finished sprint without snapshot", true);

        mvc.perform(get(BASE_URL + "/{sprintId}/burnup", sprint.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error", is("SPRINT_SNAPSHOT_NOT_FOUND")))
                .andExpect(jsonPath("$.status", is(409)));
    }

    private Sprint createSprint(String name, boolean finished) {
        return sprintRepository.save(Sprint.builder()
                .name(name)
                .startDate(ZonedDateTime.parse(SPRINT_START))
                .endDate(finished ? ZonedDateTime.parse(SPRINT_END) : null)
                .project(project)
                .sprintIssues(new HashSet<>())
                .active(!finished)
                .isDone(finished)
                .build());
    }

    private void saveSnapshot(Sprint sprint, int issueId, int estimation, boolean completed, String completedAt) {
        sprintIssueSnapshotRepository.save(SprintIssueSnapshot.builder()
                .sprintId(sprint.getId())
                .issueId(issueId)
                .issueName("Issue " + issueId)
                .estimation(estimation)
                .completed(completed)
                .completedAt(completedAt == null ? null : ZonedDateTime.parse(completedAt))
                .snapshotDate(ZonedDateTime.parse(SPRINT_END))
                .build());
    }

    private void saveScopeEvent(Sprint sprint, int issueId, SprintScopeEventType type, int estimation, String occurredAt) {
        sprintScopeEventRepository.save(SprintScopeEvent.builder()
                .sprintId(sprint.getId())
                .issueId(issueId)
                .type(type)
                .estimation(estimation)
                .occurredAt(ZonedDateTime.parse(occurredAt))
                .build());
    }
}