package io.github.student.agile.integration;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.exception.ApiExceptionHandler;
import io.github.student.agile.resource.domain.Backlog;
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
import io.github.student.agile.resource.service.IssueService;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.HashSet;

import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_PROGRESS;
import static io.github.student.agile.resource.domain.dictionary.SprintScopeEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintScopeEventType.REMOVED;
import static io.github.student.agile.resource.domain.dictionary.SprintScopeEventType.START;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = TestConfiguration.class)
@Import({ApiExceptionHandler.class, SprintBurndownRestControllerIntegrationTest.FixedClockConfiguration.class})
class SprintBurndownRestControllerIntegrationTest {

    private static final String BASE_URL = "/api/analytics/sprints";
    private static final String SPRINT_START = "2026-12-01T09:00:00Z";
    private static final Instant NOW = Instant.parse("2026-12-03T12:00:00Z");

    @org.springframework.boot.test.context.TestConfiguration
    static class FixedClockConfiguration {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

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

    @Autowired
    private IssueService issueService;

    private Sprint sprint;

    @BeforeEach
    void setUp() {
        Project project = projectRepository.save(Project.builder()
                .name("Burndown project")
                .description("Integration test project")
                .sprints(new HashSet<>())
                .build());

        sprint = sprintRepository.save(Sprint.builder()
                .name("Sprint burndown")
                .startDate(ZonedDateTime.parse(SPRINT_START))
                .project(project)
                .sprintIssues(new HashSet<>())
                .active(true)
                .isDone(false)
                .build());
    }

    @Test
    void getSprintBurndownReturnsPointsForActiveSprint() throws Exception {
        Issue completed = saveIssue("Completed task", 5, DONE.getStatusID(), ZonedDateTime.parse("2026-12-02T10:00:00Z"));
        Issue uncompleted = saveIssue("Uncompleted task", 3, IN_PROGRESS.getStatusID(), null);
        saveScopeEvent(completed, START, 5, SPRINT_START);
        saveScopeEvent(uncompleted, START, 3, SPRINT_START);

        mvc.perform(get(BASE_URL + "/{sprintId}/burndown", sprint.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId", is(sprint.getId())))
                .andExpect(jsonPath("$.sprintName", is("Sprint burndown")))
                .andExpect(jsonPath("$.projectId", is(sprint.getProject().getId())))
                .andExpect(jsonPath("$.estimationUnit", is("STORY_POINTS")))
                .andExpect(jsonPath("$.historyComplete", is(true)))
                .andExpect(jsonPath("$.points", hasSize(4)))
                .andExpect(jsonPath("$.points[*].type", contains("START", "END_OF_DAY", "END_OF_DAY", "CURRENT")))
                .andExpect(jsonPath("$.points[*].remainingWork", contains(8, 8, 3, 3)))
                .andExpect(jsonPath("$.points[0].date", is("2026-12-01T09:00:00Z")))
                .andExpect(jsonPath("$.points[1].date", is("2026-12-02T00:00:00Z")))
                .andExpect(jsonPath("$.points[3].date", is("2026-12-03T12:00:00Z")));
    }

    @Test
    void getSprintBurndownIncludesScopeChangesDuringSprint() throws Exception {
        Issue initial = saveIssue("Initial task", 5, IN_PROGRESS.getStatusID(), null);
        Issue added = saveIssue("Added task", 2, IN_PROGRESS.getStatusID(), null);
        Issue removed = saveIssue("Removed completed task", 3, DONE.getStatusID(), ZonedDateTime.parse("2026-12-01T15:00:00Z"));
        removed.setSprint(null);
        issueRepository.save(removed);

        saveScopeEvent(initial, START, 5, SPRINT_START);
        saveScopeEvent(removed, START, 3, SPRINT_START);
        saveScopeEvent(added, ADDED, 2, "2026-12-02T10:00:00Z");
        saveScopeEvent(removed, REMOVED, 3, "2026-12-02T11:00:00Z");

        mvc.perform(get(BASE_URL + "/{sprintId}/burndown", sprint.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.points[*].remainingWork", contains(8, 5, 7, 7)));
    }

    @Test
    void getSprintBurndownUsesSnapshotForCompletedSprint() throws Exception {
        sprint.setActive(false);
        sprint.setIsDone(true);
        sprint.setEndDate(ZonedDateTime.parse("2026-12-02T16:00:00Z"));
        sprintRepository.save(sprint);

        saveSnapshot(101, 5, true, ZonedDateTime.parse("2026-12-02T10:00:00Z"));
        saveSnapshot(102, 3, false, null);
        saveScopeEvent(101, START, 5, SPRINT_START);
        saveScopeEvent(102, START, 3, SPRINT_START);

        mvc.perform(get(BASE_URL + "/{sprintId}/burndown", sprint.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.historyComplete", is(true)))
                .andExpect(jsonPath("$.points[*].type", contains("START", "END_OF_DAY", "END_OF_DAY")))
                .andExpect(jsonPath("$.points[*].remainingWork", contains(8, 8, 3)))
                .andExpect(jsonPath("$.points[2].date", is("2026-12-02T16:00:00Z")));
    }

    @Test
    void getSprintBurndownReturnsStartAndLastPointWhenSprintHasNoScopeHistory() throws Exception {
        saveIssue("Completed task", 5, DONE.getStatusID(), ZonedDateTime.parse("2026-12-02T10:00:00Z"));
        saveIssue("Task without estimation", null, IN_PROGRESS.getStatusID(), null);
        saveIssue("Uncompleted task", 2, IN_PROGRESS.getStatusID(), null);

        mvc.perform(get(BASE_URL + "/{sprintId}/burndown", sprint.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.historyComplete", is(false)))
                .andExpect(jsonPath("$.points[*].type", contains("START", "CURRENT")))
                .andExpect(jsonPath("$.points[*].remainingWork", contains(7, 2)));
    }

    @Test
    void getSprintBurndownReturnsConflictForSprintThatWasNotStarted() throws Exception {
        sprint.setActive(false);
        sprintRepository.save(sprint);

        mvc.perform(get(BASE_URL + "/{sprintId}/burndown", sprint.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error", is("SPRINT_NOT_STARTED")))
                .andExpect(jsonPath("$.status", is(409)));
    }

    @Test
    void getSprintBurndownReturnsConflictWhenCompletedSprintHasNoSnapshot() throws Exception {
        sprint.setActive(false);
        sprint.setIsDone(true);
        sprintRepository.save(sprint);

        mvc.perform(get(BASE_URL + "/{sprintId}/burndown", sprint.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error", is("SPRINT_SNAPSHOT_NOT_FOUND")))
                .andExpect(jsonPath("$.status", is(409)));
    }

    @Test
    void getSprintBurndownReturnsNotFoundForUnknownSprint() throws Exception {
        mvc.perform(get(BASE_URL + "/{sprintId}/burndown", 999999)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error", is("SPRINT_NOT_FOUND")))
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    void getSprintBurndownReturnsBadRequestForNonNumericSprintId() throws Exception {
        mvc.perform(get(BASE_URL + "/{sprintId}/burndown", "invalid")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getSprintBurndownKeepsWorkOfCompletedIssueDeletedDuringSprint() throws Exception {
        Issue completed = saveBacklogIssue("Completed task", 5, DONE.getStatusID(), ZonedDateTime.parse("2026-12-02T10:00:00Z"));
        Issue uncompleted = saveBacklogIssue("Uncompleted task", 3, IN_PROGRESS.getStatusID(), null);
        saveScopeEvent(completed, START, 5, SPRINT_START);
        saveScopeEvent(uncompleted, START, 3, SPRINT_START);

        issueService.deleteIssue(completed.getId());

        mvc.perform(get(BASE_URL + "/{sprintId}/burndown", sprint.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.historyComplete", is(true)))
                .andExpect(jsonPath("$.points[*].remainingWork", contains(8, 8, 3, 3)));
    }

    @Test
    void getSprintBurndownRemovesWorkOfUncompletedIssueDeletedDuringSprint() throws Exception {
        Issue completed = saveBacklogIssue("Completed task", 5, DONE.getStatusID(), ZonedDateTime.parse("2026-12-02T10:00:00Z"));
        Issue uncompleted = saveBacklogIssue("Uncompleted task", 3, IN_PROGRESS.getStatusID(), null);
        saveScopeEvent(completed, START, 5, SPRINT_START);
        saveScopeEvent(uncompleted, START, 3, SPRINT_START);

        issueService.deleteIssue(uncompleted.getId());

        mvc.perform(get(BASE_URL + "/{sprintId}/burndown", sprint.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.historyComplete", is(true)))
                .andExpect(jsonPath("$.points[*].remainingWork", contains(8, 8, 3, 0)));
    }

    @Test
    void getSprintBurndownReturnsStartAndLastPointWhenSprintIssueHasNoScopeEntryEvent() throws Exception {
        saveIssue("Task from before scope history", 5, IN_PROGRESS.getStatusID(), null);
        Issue added = saveIssue("Added task", 2, IN_PROGRESS.getStatusID(), null);
        saveScopeEvent(added, ADDED, 2, "2026-12-02T10:00:00Z");

        mvc.perform(get(BASE_URL + "/{sprintId}/burndown", sprint.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.historyComplete", is(false)))
                .andExpect(jsonPath("$.points[*].type", contains("START", "CURRENT")))
                .andExpect(jsonPath("$.points[*].remainingWork", contains(7, 7)));
    }

    private Issue saveBacklogIssue(String name, Integer estimation, Integer statusId, ZonedDateTime completedAt) {
        Project project = sprint.getProject();
        if (project.getBacklog() == null) {
            project.setBacklog(new Backlog());
            projectRepository.save(project);
        }
        Issue issue = saveIssue(name, estimation, statusId, completedAt);
        issue.setProjectID(project.getId());
        return issueRepository.save(issue);
    }

    private Issue saveIssue(String name, Integer estimation, Integer statusId, ZonedDateTime completedAt) {
        IssueStatus issueStatus = issueStatusRepository.findById(statusId).orElseThrow();
        return issueRepository.save(Issue.builder()
                .name(name)
                .estimation(estimation)
                .issueStatus(issueStatus)
                .completedAt(completedAt)
                .sprint(sprint)
                .build());
    }

    private void saveSnapshot(Integer issueId, Integer estimation, boolean completed, ZonedDateTime completedAt) {
        sprintIssueSnapshotRepository.save(SprintIssueSnapshot.builder()
                .sprintId(sprint.getId())
                .issueId(issueId)
                .issueName("Snapshot issue " + issueId)
                .estimation(estimation)
                .completed(completed)
                .completedAt(completedAt)
                .statusName(completed ? "DONE" : "IN_PROGRESS")
                .snapshotDate(sprint.getEndDate())
                .build());
    }

    private void saveScopeEvent(Issue issue, SprintScopeEventType type, Integer estimation, String occurredAt) {
        saveScopeEvent(issue.getId(), type, estimation, occurredAt);
    }

    private void saveScopeEvent(Integer issueId, SprintScopeEventType type, Integer estimation, String occurredAt) {
        sprintScopeEventRepository.save(SprintScopeEvent.builder()
                .sprintId(sprint.getId())
                .issueId(issueId)
                .type(type)
                .estimation(estimation)
                .occurredAt(ZonedDateTime.parse(occurredAt))
                .build());
    }
}
