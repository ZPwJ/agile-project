package io.github.student.agile.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.exception.ApiExceptionHandler;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueStatus;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueSnapshot;
import io.github.student.agile.resource.domain.SprintScopeEvent;
import io.github.student.agile.resource.dto.SprintDTO;
import io.github.student.agile.resource.dto.request.IssueMRO;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintIssueSnapshotRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.repository.SprintScopeEventRepository;
import io.github.student.agile.resource.service.SprintAnalyticsData;
import io.github.student.agile.resource.service.SprintAnalyticsDataProvider;
import io.github.student.agile.resource.service.SprintService;
import jakarta.persistence.EntityManager;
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
import java.util.List;

import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_PROGRESS;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_TESTS;
import static io.github.student.agile.resource.domain.dictionary.SprintScopeEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintScopeEventType.REMOVED;
import static io.github.student.agile.resource.domain.dictionary.SprintScopeEventType.START;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = TestConfiguration.class)
@Import(ApiExceptionHandler.class)
class SprintAnalyticsRestControllerIntegrationTest {

    private static final String BASE_URL = "/api/analytics/sprints";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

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

    @Autowired
    private SprintService sprintService;

    @Autowired
    private SprintAnalyticsDataProvider analyticsDataProvider;

    @Autowired
    private EntityManager entityManager;

    private Sprint sprint;

    @BeforeEach
    void setUp() {
        Project project = projectRepository.save(Project.builder()
                .name("Analytics project")
                .description("Integration test project")
                .sprints(new HashSet<>())
                .build());

        sprint = sprintRepository.save(Sprint.builder()
                .name("Sprint analytics")
                .startDate(ZonedDateTime.parse("2026-12-01T09:00:00Z"))
                .endDate(ZonedDateTime.parse("2026-12-05T18:00:00Z"))
                .project(project)
                .sprintIssues(new HashSet<>())
                .active(false)
                .isDone(false)
                .build());
    }

    @Test
    void reportsFinalMetricsAfterCreatingUpdatingAndClosingSprintThroughApi() throws Exception {
        Integer projectId = sprint.getProject().getId();
        SprintDTO plan = SprintDTO.builder()
                .name("Planned sprint")
                .projectID(projectId)
                .build();
        String created = mvc.perform(post("/api/sprint")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(plan)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Integer sprintId = objectMapper.readValue(created, SprintDTO.class).getId();
        plan.setId(sprintId);
        plan.setName("Release sprint");
        plan.setSprintGoal("Ship the release");

        mvc.perform(put("/api/sprint")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(plan)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Release sprint")))
                .andExpect(jsonPath("$.sprintGoal", is("Ship the release")));

        IssueStatus done = issueStatusRepository.findById(DONE.getStatusID()).orElseThrow();
        Issue completed = issueRepository.save(Issue.builder()
                .name("Completed task")
                .projectID(projectId)
                .issueStatus(done)
                .estimation(5)
                .build());
        Issue completedWithoutEstimate = issueRepository.save(Issue.builder()
                .name("Completed task without an estimate")
                .projectID(projectId)
                .issueStatus(done)
                .build());
        Issue unfinishedWithoutEstimate = issueRepository.save(Issue.builder()
                .name("Unfinished task without an estimate")
                .projectID(projectId)
                .build());

        for (Issue issue : List.of(completed, completedWithoutEstimate, unfinishedWithoutEstimate)) {
            mvc.perform(post("/api/sprint/{sprintId}/issue/{issueId}", sprintId, issue.getId()))
                    .andExpect(status().isOk());
        }
        mvc.perform(patch("/api/sprint/start/{id}", sprintId))
                .andExpect(status().isOk());
        mvc.perform(get("/api/sprint/active/{projectId}", projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(sprintId)));

        mvc.perform(patch("/api/sprint/project/{id}/stop", projectId))
                .andExpect(status().isOk());
        mvc.perform(get("/api/sprint/non-activated/{projectId}", projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(sprint.getId())));

        IssueMRO estimateUpdate = IssueMRO.builder()
                .issueID(completed.getId())
                .name(completed.getName())
                .description("Re-estimated after sprint closure")
                .estimation(13)
                .build();
        mvc.perform(put("/api/issue")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(estimateUpdate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estimation", is(13)));
        mvc.perform(get("/api/issue/details/{id}", completed.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estimation", is(13)));
        entityManager.flush();
        entityManager.clear();

        mvc.perform(get(BASE_URL + "/{sprintId}/summary", sprintId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintName", is("Release sprint")))
                .andExpect(jsonPath("$.initialIssueCount", is(3)))
                .andExpect(jsonPath("$.totalIssues", is(3)))
                .andExpect(jsonPath("$.completedIssues", is(2)))
                .andExpect(jsonPath("$.uncompletedIssues", is(1)))
                .andExpect(jsonPath("$.velocity", is(5)))
                .andExpect(jsonPath("$.uncompletedEstimateSum", is(0)));
    }

    @Test
    void reportsOnlyIssuesAssignedToTheRequestedSprintAfterCompletion() throws Exception {
        Integer projectId = sprint.getProject().getId();
        sprint.setStartDate(null);
        Sprint otherSprint = sprintRepository.save(Sprint.builder()
                .name("Another sprint")
                .project(sprint.getProject())
                .active(false)
                .isDone(false)
                .build());
        IssueStatus inTests = issueStatusRepository.findById(IN_TESTS.getStatusID()).orElseThrow();
        IssueStatus done = issueStatusRepository.findById(DONE.getStatusID()).orElseThrow();
        Issue issue = issueRepository.save(Issue.builder()
                .name("Task ready to complete")
                .projectID(projectId)
                .issueStatus(inTests)
                .estimation(5)
                .build());
        issueRepository.save(Issue.builder()
                .name("Completed task in another sprint")
                .projectID(projectId)
                .sprint(otherSprint)
                .issueStatus(done)
                .estimation(13)
                .build());

        Integer sprintId = sprint.getId();
        sprintService.addIssueToSprint(issue.getId(), sprintId);
        sprintService.startSprint(sprintId);

        mvc.perform(get("/api/issue/sprint/{id}", sprintId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(issue.getId())));
        mvc.perform(get(BASE_URL + "/{sprintId}/summary", sprintId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.velocity", is(0)))
                .andExpect(jsonPath("$.uncompletedEstimateSum", is(5)));

        mvc.perform(patch("/api/issue/{id}/status/{statusId}", issue.getId(), DONE.getStatusID()))
                .andExpect(status().isOk());
        entityManager.flush();
        entityManager.clear();

        mvc.perform(get(BASE_URL + "/{sprintId}/summary", sprintId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.initialIssueCount", is(1)))
                .andExpect(jsonPath("$.totalIssues", is(1)))
                .andExpect(jsonPath("$.completedIssues", is(1)))
                .andExpect(jsonPath("$.uncompletedIssues", is(0)))
                .andExpect(jsonPath("$.velocity", is(5)));
    }

    @Test
    void deletingPlannedSprintDetachesItsIssuesAndRemovesItsReport() throws Exception {
        Issue issue = issueRepository.save(Issue.builder()
                .name("Planned task")
                .projectID(sprint.getProject().getId())
                .build());
        Integer sprintId = sprint.getId();
        sprintService.addIssueToSprint(issue.getId(), sprintId);

        mvc.perform(delete("/api/sprint/{id}", sprintId))
                .andExpect(status().isOk());
        entityManager.flush();
        entityManager.clear();

        assertNull(issueRepository.findById(issue.getId()).orElseThrow().getSprint());
        mvc.perform(get(BASE_URL + "/{sprintId}/summary", sprintId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error", is("SPRINT_NOT_FOUND")));
    }

    @Test
    void getSprintSummaryReturnsCalculatedResponse() throws Exception {
        IssueStatus done = issueStatusRepository.findById(DONE.getStatusID()).orElseThrow();
        IssueStatus inProgress = issueStatusRepository.findById(IN_PROGRESS.getStatusID()).orElseThrow();

        issueRepository.save(Issue.builder()
                .name("Completed task")
                .estimation(5)
                .issueStatus(done)
                .sprint(sprint)
                .build());

        issueRepository.save(Issue.builder()
                .name("Uncompleted task")
                .estimation(3)
                .issueStatus(inProgress)
                .sprint(sprint)
                .build());

        mvc.perform(get(BASE_URL + "/{sprintId}/summary", sprint.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId", is(sprint.getId())))
                .andExpect(jsonPath("$.sprintName", is("Sprint analytics")))
                .andExpect(jsonPath("$.projectId", is(sprint.getProject().getId())))
                .andExpect(jsonPath("$.totalIssues", is(2)))
                .andExpect(jsonPath("$.completedIssues", is(1)))
                .andExpect(jsonPath("$.uncompletedIssues", is(1)))
                .andExpect(jsonPath("$.velocity", is(5)))
                .andExpect(jsonPath("$.uncompletedEstimateSum", is(3)));
    }

    @Test
    void getSprintSummaryReturnsEmptyMetricsForSprintWithoutIssues() throws Exception {
        mvc.perform(get(BASE_URL + "/{sprintId}/summary", sprint.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.initialIssueCount", nullValue()))
                .andExpect(jsonPath("$.totalIssues", is(0)))
                .andExpect(jsonPath("$.completedIssues", is(0)))
                .andExpect(jsonPath("$.uncompletedIssues", is(0)))
                .andExpect(jsonPath("$.velocity", is(0)))
                .andExpect(jsonPath("$.uncompletedEstimateSum", is(0)));
    }

    @Test
    void getSprintSummaryTreatsMissingEstimationAsZero() throws Exception {
        IssueStatus done = issueStatusRepository.findById(DONE.getStatusID()).orElseThrow();

        issueRepository.save(Issue.builder()
                .name("Task without estimation")
                .estimation(null)
                .issueStatus(done)
                .sprint(sprint)
                .build());

        mvc.perform(get(BASE_URL + "/{sprintId}/summary", sprint.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalIssues", is(1)))
                .andExpect(jsonPath("$.completedIssues", is(1)))
                .andExpect(jsonPath("$.velocity", is(0)));
    }

    @Test
    void getSprintSummaryReturnsNotFoundForUnknownSprint() throws Exception {
        mvc.perform(get(BASE_URL + "/{sprintId}/summary", 999999)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error", is("SPRINT_NOT_FOUND")))
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    void getSprintSummaryReturnsBadRequestForNonNumericSprintId() throws Exception {
        mvc.perform(get(BASE_URL + "/{sprintId}/summary", "invalid")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getSprintSummaryReturnsConflictWhenCompletedSprintHasNoSnapshot() throws Exception {
        sprint.setIsDone(true);
        sprintRepository.save(sprint);

        mvc.perform(get(BASE_URL + "/{sprintId}/summary", sprint.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error", is("SPRINT_SNAPSHOT_NOT_FOUND")))
                .andExpect(jsonPath("$.status", is(409)));
    }

    @Test
    void rejectsIssueFromAnotherProjectWithoutChangingSprintScope() throws Exception {
        Project anotherProject = projectRepository.save(Project.builder()
                .name("Another analytics project")
                .build());
        Issue issue = issueRepository.save(Issue.builder()
                .name("Another project's task")
                .projectID(anotherProject.getId())
                .build());
        sprint.setActive(true);

        mvc.perform(post("/api/sprint/{sprintId}/issue/{issueId}", sprint.getId(), issue.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error", is("ISSUE_PROJECT_MISMATCH")));

        assertNull(issueRepository.findById(issue.getId()).orElseThrow().getSprint());
        assertTrue(sprintScopeEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId()).isEmpty());
    }

    @Test
    void rejectsRemovingIssueFromAnotherSprint() throws Exception {
        sprint.setActive(true);
        Sprint otherSprint = sprintRepository.save(Sprint.builder()
                .name("Other sprint")
                .project(sprint.getProject())
                .active(true)
                .isDone(false)
                .build());
        Issue issue = issueRepository.save(Issue.builder()
                .name("Assigned task")
                .projectID(sprint.getProject().getId())
                .sprint(sprint)
                .build());

        mvc.perform(delete("/api/sprint/{sprintId}/issue/delete/{issueId}", otherSprint.getId(), issue.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error", is("ISSUE_SPRINT_MISMATCH")));

        entityManager.flush();
        entityManager.clear();
        Issue savedIssue = issueRepository.findById(issue.getId()).orElseThrow();
        assertEquals(sprint.getId(), savedIssue.getSprint().getId());
        assertTrue(sprintScopeEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId()).isEmpty());
        assertTrue(sprintScopeEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(otherSprint.getId()).isEmpty());
    }

    @Test
    void rejectsAddingIssueToFinishedSprint() throws Exception {
        sprint.setIsDone(true);
        Issue issue = issueRepository.save(Issue.builder()
                .name("Unassigned task")
                .projectID(sprint.getProject().getId())
                .build());

        mvc.perform(post("/api/sprint/{sprintId}/issue/{issueId}", sprint.getId(), issue.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error", is("SPRINT_ALREADY_FINISHED")));

        entityManager.flush();
        entityManager.clear();
        assertNull(issueRepository.findById(issue.getId()).orElseThrow().getSprint());
        assertTrue(sprintScopeEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId()).isEmpty());
    }

    @Test
    void rejectsRestartingFinishedSprintEvenIfItHasAnAssignedIssue() throws Exception {
        sprint.setIsDone(true);
        sprint.setStartDate(null);
        issueRepository.save(Issue.builder()
                .name("Previously assigned task")
                .projectID(sprint.getProject().getId())
                .sprint(sprint)
                .build());
        entityManager.flush();
        entityManager.clear();

        mvc.perform(patch("/api/sprint/start/{sprintId}", sprint.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error", is("SPRINT_ALREADY_FINISHED")));

        entityManager.flush();
        entityManager.clear();
        Sprint savedSprint = sprintRepository.findById(sprint.getId()).orElseThrow();
        assertEquals(false, savedSprint.getActive());
        assertEquals(true, savedSprint.getIsDone());
        assertNull(savedSprint.getStartDate());
        assertTrue(sprintScopeEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId()).isEmpty());
    }

    @Test
    void getSprintSummaryReturnsZeroFinalMetricsAfterLastIssueIsRemoved() throws Exception {
        Issue issue = issueRepository.save(Issue.builder()
                .name("Removed task")
                .projectID(sprint.getProject().getId())
                .estimation(5)
                .build());
        Integer sprintId = sprint.getId();
        Integer projectId = sprint.getProject().getId();

        sprint.setStartDate(null);
        sprintService.addIssueToSprint(issue.getId(), sprintId);
        sprintService.startSprint(sprintId);
        mvc.perform(delete("/api/sprint/{sprintId}/issue/delete/{issueId}", sprintId, issue.getId()))
                .andExpect(status().isOk());
        sprintService.stopSprint(projectId);
        entityManager.flush();
        entityManager.clear();

        mvc.perform(get(BASE_URL + "/{sprintId}/summary", sprintId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.initialIssueCount", is(1)))
                .andExpect(jsonPath("$.totalIssues", is(0)))
                .andExpect(jsonPath("$.completedIssues", is(0)))
                .andExpect(jsonPath("$.uncompletedIssues", is(0)))
                .andExpect(jsonPath("$.velocity", is(0)))
                .andExpect(jsonPath("$.uncompletedEstimateSum", is(0)));

        SprintAnalyticsData analyticsData = analyticsDataProvider.getSprintAnalyticsData(sprintId);
        assertTrue(analyticsData.issues().isEmpty());
        assertEquals(2, analyticsData.scopeEvents().size());
        assertEquals(START, analyticsData.scopeEvents().getFirst().getType());
        assertEquals(REMOVED, analyticsData.scopeEvents().getLast().getType());
    }

    @Test
    void getSprintSummaryUsesSnapshotForCompletedSprint() throws Exception {
        sprint.setIsDone(true);
        sprint.setEndDate(ZonedDateTime.parse("2026-12-05T18:00:00Z"));
        sprintRepository.save(sprint);

        sprintScopeEventRepository.save(SprintScopeEvent.builder()
                .sprintId(sprint.getId())
                .issueId(101)
                .type(START)
                .estimation(5)
                .occurredAt(sprint.getStartDate())
                .build());
        sprintScopeEventRepository.save(SprintScopeEvent.builder()
                .sprintId(sprint.getId())
                .issueId(102)
                .type(ADDED)
                .estimation(3)
                .occurredAt(sprint.getStartDate().plusDays(1))
                .build());

        sprintIssueSnapshotRepository.save(SprintIssueSnapshot.builder()
                .sprintId(sprint.getId())
                .issueId(101)
                .issueName("Completed snapshot issue")
                .estimation(5)
                .completed(true)
                .statusName("DONE")
                .snapshotDate(ZonedDateTime.parse("2026-12-05T18:00:00Z"))
                .build());

        sprintIssueSnapshotRepository.save(SprintIssueSnapshot.builder()
                .sprintId(sprint.getId())
                .issueId(102)
                .issueName("Uncompleted snapshot issue")
                .estimation(3)
                .completed(false)
                .statusName("IN_PROGRESS")
                .snapshotDate(ZonedDateTime.parse("2026-12-05T18:00:00Z"))
                .build());

        mvc.perform(get(BASE_URL + "/{sprintId}/summary", sprint.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.initialIssueCount", is(1)))
                .andExpect(jsonPath("$.totalIssues", is(2)))
                .andExpect(jsonPath("$.completedIssues", is(1)))
                .andExpect(jsonPath("$.uncompletedIssues", is(1)))
                .andExpect(jsonPath("$.velocity", is(5)))
                .andExpect(jsonPath("$.uncompletedEstimateSum", is(3)))
                .andExpect(jsonPath("$.estimationUnit", is("STORY_POINTS")));
    }
}
