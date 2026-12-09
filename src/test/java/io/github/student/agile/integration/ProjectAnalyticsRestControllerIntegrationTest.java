package io.github.student.agile.integration;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.exception.ApiExceptionHandler;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueStatus;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueSnapshot;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintIssueSnapshotRepository;
import io.github.student.agile.resource.repository.SprintRepository;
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

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.HashSet;

import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_PROGRESS;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = TestConfiguration.class)
@Import(ApiExceptionHandler.class)
class ProjectAnalyticsRestControllerIntegrationTest {

    private static final String BASE_URL = "/api/analytics/projects";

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

    private Project project;
    private Project otherProject;

    @BeforeEach
    void setUp() {
        project = projectRepository.save(Project.builder()
                .name("Comparison Project")
                .description("Main integration test project")
                .sprints(new HashSet<>())
                .build());

        otherProject = projectRepository.save(Project.builder()
                .name("Other Project")
                .description("Project for isolation check")
                .sprints(new HashSet<>())
                .build());
    }

    @Test
    void compareProjectSprintsReturnsSortedMetricsAndIsolatesProjectData() throws Exception {
        IssueStatus done = issueStatusRepository.findById(DONE.getStatusID()).orElseThrow();
        IssueStatus inProgress = issueStatusRepository.findById(IN_PROGRESS.getStatusID()).orElseThrow();

        // Unscheduled sprint (startDate == null -> should be sorted last)
        Sprint unscheduledSprint = sprintRepository.save(Sprint.builder()
                .name("Sprint 3 - Planned")
                .startDate(null)
                .endDate(null)
                .project(project)
                .sprintIssues(new HashSet<>())
                .active(false)
                .isDone(false)
                .build());

        // Completed sprint using snapshot (earliest -> should be sorted first)
        Sprint completedSprint = sprintRepository.save(Sprint.builder()
                .name("Sprint 1 - Closed")
                .startDate(ZonedDateTime.parse("2026-11-01T09:00:00Z"))
                .endDate(ZonedDateTime.parse("2026-11-10T18:00:00Z"))
                .project(project)
                .sprintIssues(new HashSet<>())
                .active(false)
                .isDone(true)
                .build());

        sprintIssueSnapshotRepository.save(SprintIssueSnapshot.builder()
                .sprintId(completedSprint.getId())
                .issueId(1001)
                .issueName("Snapshot Done")
                .estimation(8)
                .completed(true)
                .statusName("DONE")
                .snapshotDate(ZonedDateTime.parse("2026-11-10T18:00:00Z"))
                .build());

        sprintIssueSnapshotRepository.save(SprintIssueSnapshot.builder()
                .sprintId(completedSprint.getId())
                .issueId(1002)
                .issueName("Snapshot Unestimated Done")
                .estimation(null)
                .completed(true)
                .statusName("DONE")
                .snapshotDate(ZonedDateTime.parse("2026-11-10T18:00:00Z"))
                .build());

        sprintIssueSnapshotRepository.save(SprintIssueSnapshot.builder()
                .sprintId(completedSprint.getId())
                .issueId(1003)
                .issueName("Snapshot Open")
                .estimation(3)
                .completed(false)
                .statusName("IN_PROGRESS")
                .snapshotDate(ZonedDateTime.parse("2026-11-10T18:00:00Z"))
                .build());

        // Open sprint using current issues (second chronologically)
        Sprint openSprint = sprintRepository.save(Sprint.builder()
                .name("Sprint 2 - Active")
                .startDate(ZonedDateTime.parse("2026-12-01T09:00:00Z"))
                .endDate(null)
                .project(project)
                .sprintIssues(new HashSet<>())
                .active(true)
                .isDone(false)
                .build());

        issueRepository.save(Issue.builder()
                .name("Done task")
                .estimation(5)
                .issueStatus(done)
                .sprint(openSprint)
                .build());

        issueRepository.save(Issue.builder()
                .name("In progress task")
                .estimation(2)
                .issueStatus(inProgress)
                .sprint(openSprint)
                .build());

        // Sprint belonging to another project (must NOT appear in response)
        Sprint foreignSprint = sprintRepository.save(Sprint.builder()
                .name("Foreign Sprint")
                .startDate(ZonedDateTime.parse("2026-11-05T09:00:00Z"))
                .endDate(ZonedDateTime.parse("2026-11-15T18:00:00Z"))
                .project(otherProject)
                .sprintIssues(new HashSet<>())
                .active(false)
                .isDone(false)
                .build());

        issueRepository.save(Issue.builder()
                .name("Foreign task")
                .estimation(13)
                .issueStatus(done)
                .sprint(foreignSprint)
                .build());

        mvc.perform(get(BASE_URL + "/{projectId}/sprints/comparison", project.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId", is(project.getId())))
                .andExpect(jsonPath("$.projectName", is("Comparison Project")))
                .andExpect(jsonPath("$.from", is(nullValue())))
                .andExpect(jsonPath("$.to", is(nullValue())))
                .andExpect(jsonPath("$.sprints", hasSize(3)))
                .andExpect(jsonPath("$.sprints[0].sprintId", is(completedSprint.getId())))
                .andExpect(jsonPath("$.sprints[0].totalIssues", is(3)))
                .andExpect(jsonPath("$.sprints[0].completedIssues", is(2)))
                .andExpect(jsonPath("$.sprints[0].uncompletedIssues", is(1)))
                .andExpect(jsonPath("$.sprints[0].velocity", is(8)))
                .andExpect(jsonPath("$.sprints[0].uncompletedEstimateSum", is(3)))
                .andExpect(jsonPath("$.sprints[0].estimationUnit", is("STORY_POINTS")))
                .andExpect(jsonPath("$.sprints[1].sprintId", is(openSprint.getId())))
                .andExpect(jsonPath("$.sprints[1].totalIssues", is(2)))
                .andExpect(jsonPath("$.sprints[1].completedIssues", is(1)))
                .andExpect(jsonPath("$.sprints[1].uncompletedIssues", is(1)))
                .andExpect(jsonPath("$.sprints[1].velocity", is(5)))
                .andExpect(jsonPath("$.sprints[1].uncompletedEstimateSum", is(2)))
                .andExpect(jsonPath("$.sprints[2].sprintId", is(unscheduledSprint.getId())))
                .andExpect(jsonPath("$.sprints[2].totalIssues", is(0)))
                .andExpect(jsonPath("$.sprints[2].velocity", is(0)));
    }

    @Test
    void compareProjectSprintsFiltersByDateRange() throws Exception {
        Sprint novemberSprint = sprintRepository.save(Sprint.builder()
                .name("November Sprint")
                .startDate(ZonedDateTime.parse("2026-11-01T09:00:00Z"))
                .endDate(ZonedDateTime.parse("2026-11-15T18:00:00Z"))
                .project(project)
                .sprintIssues(new HashSet<>())
                .active(false)
                .isDone(false)
                .build());

        Sprint decemberSprint = sprintRepository.save(Sprint.builder()
                .name("December Sprint")
                .startDate(ZonedDateTime.parse("2026-12-02T09:00:00Z"))
                .endDate(ZonedDateTime.parse("2026-12-12T18:00:00Z"))
                .project(project)
                .sprintIssues(new HashSet<>())
                .active(false)
                .isDone(false)
                .build());

        sprintRepository.save(Sprint.builder()
                .name("January Sprint")
                .startDate(ZonedDateTime.parse("2027-01-05T09:00:00Z"))
                .endDate(ZonedDateTime.parse("2027-01-15T18:00:00Z"))
                .project(project)
                .sprintIssues(new HashSet<>())
                .active(false)
                .isDone(false)
                .build());

        mvc.perform(get(BASE_URL + "/{projectId}/sprints/comparison", project.getId())
                        .param("from", "2026-12-01")
                        .param("to", "2026-12-31")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from", is("2026-12-01")))
                .andExpect(jsonPath("$.to", is("2026-12-31")))
                .andExpect(jsonPath("$.sprints", hasSize(1)))
                .andExpect(jsonPath("$.sprints[0].sprintId", is(decemberSprint.getId())))
                .andExpect(jsonPath("$.sprints[0].sprintName", is("December Sprint")));

        // Verify November sprint is returned when filtering November
        mvc.perform(get(BASE_URL + "/{projectId}/sprints/comparison", project.getId())
                        .param("from", "2026-11-10")
                        .param("to", "2026-11-20")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprints", hasSize(1)))
                .andExpect(jsonPath("$.sprints[0].sprintId", is(novemberSprint.getId())));
    }

    @Test
    void compareProjectSprintsIncludesCurrentlyActiveSprintInDateRange() throws Exception {
        LocalDate todayUtc = LocalDate.now(ZoneOffset.UTC);

        Sprint activeSprint = sprintRepository.save(Sprint.builder()
                .name("Running Sprint")
                .startDate(todayUtc.minusDays(5).atTime(9, 0).atZone(ZoneOffset.UTC))
                .endDate(null)
                .project(project)
                .sprintIssues(new HashSet<>())
                .active(true)
                .isDone(false)
                .build());

        mvc.perform(get(BASE_URL + "/{projectId}/sprints/comparison", project.getId())
                        .param("from", todayUtc.minusDays(1).toString())
                        .param("to", todayUtc.plusDays(2).toString())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprints", hasSize(1)))
                .andExpect(jsonPath("$.sprints[0].sprintId", is(activeSprint.getId())));
    }

    @Test
    void compareProjectSprintsReturnsEmptyListWhenNoSprintsExist() throws Exception {
        mvc.perform(get(BASE_URL + "/{projectId}/sprints/comparison", project.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId", is(project.getId())))
                .andExpect(jsonPath("$.sprints", hasSize(0)));
    }

    @Test
    void compareProjectSprintsReturnsNotFoundForUnknownProject() throws Exception {
        mvc.perform(get(BASE_URL + "/{projectId}/sprints/comparison", 999999)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error", is("PROJECT_NOT_FOUND")))
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    void compareProjectSprintsReturnsBadRequestWhenFromIsAfterTo() throws Exception {
        mvc.perform(get(BASE_URL + "/{projectId}/sprints/comparison", project.getId())
                        .param("from", "2026-12-20")
                        .param("to", "2026-12-10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("INVALID_DATE_RANGE")))
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    void compareProjectSprintsReturnsBadRequestForInvalidDateFormat() throws Exception {
        mvc.perform(get(BASE_URL + "/{projectId}/sprints/comparison", project.getId())
                        .param("from", "2026/12/01")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("VALIDATION_ERROR")))
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    void compareProjectSprintsReturnsBadRequestForNonNumericProjectId() throws Exception {
        mvc.perform(get(BASE_URL + "/{projectId}/sprints/comparison", "invalid")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("VALIDATION_ERROR")))
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    void compareProjectSprintsReturnsConflictWhenCompletedSprintHasNoSnapshot() throws Exception {
        sprintRepository.save(Sprint.builder()
                .name("Closed Without Snapshot")
                .startDate(ZonedDateTime.parse("2026-11-01T09:00:00Z"))
                .endDate(ZonedDateTime.parse("2026-11-05T18:00:00Z"))
                .project(project)
                .sprintIssues(new HashSet<>())
                .active(false)
                .isDone(true)
                .build());

        mvc.perform(get(BASE_URL + "/{projectId}/sprints/comparison", project.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error", is("SPRINT_SNAPSHOT_NOT_FOUND")))
                .andExpect(jsonPath("$.status", is(409)));
    }

    @Test
    void compareProjectSprintsReturnsZeroMetricsWhenCompletedSprintWasFinalizedWithEmptyScope() throws Exception {
        Sprint emptyClosedSprint = sprintRepository.save(Sprint.builder()
                .name("Closed With Empty Scope")
                .startDate(ZonedDateTime.parse("2026-11-01T09:00:00Z"))
                .endDate(ZonedDateTime.parse("2026-11-05T18:00:00Z"))
                .finalSnapshotRecordedAt(ZonedDateTime.parse("2026-11-05T18:00:00Z"))
                .project(project)
                .sprintIssues(new HashSet<>())
                .active(false)
                .isDone(true)
                .build());

        mvc.perform(get(BASE_URL + "/{projectId}/sprints/comparison", project.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprints", hasSize(1)))
                .andExpect(jsonPath("$.sprints[0].sprintId", is(emptyClosedSprint.getId())))
                .andExpect(jsonPath("$.sprints[0].sprintName", is("Closed With Empty Scope")))
                .andExpect(jsonPath("$.sprints[0].isDone", is(true)))
                .andExpect(jsonPath("$.sprints[0].totalIssues", is(0)))
                .andExpect(jsonPath("$.sprints[0].completedIssues", is(0)))
                .andExpect(jsonPath("$.sprints[0].uncompletedIssues", is(0)))
                .andExpect(jsonPath("$.sprints[0].velocity", is(0)))
                .andExpect(jsonPath("$.sprints[0].uncompletedEstimateSum", is(0)))
                .andExpect(jsonPath("$.sprints[0].estimationUnit", is("STORY_POINTS")));
    }
}