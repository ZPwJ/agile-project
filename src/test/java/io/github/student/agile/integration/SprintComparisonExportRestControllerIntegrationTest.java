package io.github.student.agile.integration;

import com.jayway.jsonpath.JsonPath;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_PROGRESS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = TestConfiguration.class)
@Import(ApiExceptionHandler.class)
class SprintComparisonExportRestControllerIntegrationTest {

    private static final String EXPORT_URL = "/api/analytics/projects/{projectId}/sprints/comparison/export";
    private static final String COMPARISON_URL = "/api/analytics/projects/{projectId}/sprints/comparison";
    private static final String TEXT_CSV = "text/csv";
    private static final String BOM = "\uFEFF";
    private static final String HEADER_LINE =
            "projectId,sprintId,sprintName,startDate,endDate,completedIssues,uncompletedIssues,velocity\r\n";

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
    private Sprint januarySprint;
    private Sprint februarySprint;
    private Sprint aprilSprint;

    @BeforeEach
    void setUp() {
        project = saveProject("Export project");
        IssueStatus done = issueStatusRepository.findById(DONE.getStatusID()).orElseThrow();
        IssueStatus inProgress = issueStatusRepository.findById(IN_PROGRESS.getStatusID()).orElseThrow();

        januarySprint = saveSprint(project, "Sprint 1", "2026-01-05T08:00:00Z", "2026-01-18T16:00:00Z", false);
        saveIssue(januarySprint, done, 5);
        saveIssue(januarySprint, done, null);
        saveIssue(januarySprint, inProgress, 3);

        februarySprint = saveSprint(project, "Release \"2.0\", hotfix", "2026-02-02T08:00:00Z", "2026-02-15T16:00:00Z", true);
        saveSnapshot(februarySprint, 101, true, 8);
        saveSnapshot(februarySprint, 102, false, 2);

        aprilSprint = saveSprint(project, "Sprint 3", "2026-04-06T08:00:00Z", "2026-04-19T16:00:00Z", false);

        Sprint foreignSprint = saveSprint(saveProject("Other project"), "Foreign", "2026-01-10T08:00:00Z", null, false);
        saveIssue(foreignSprint, done, 13);
    }

    @Test
    void exportReturnsCsvFileWithAllProjectSprintsInComparisonOrder() throws Exception {
        MvcResult result = mvc.perform(get(EXPORT_URL, project.getId()))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"sprint-comparison-project-" + project.getId() + ".csv\""))
                .andReturn();

        Integer projectId = project.getId();
        assertThat(body(result)).isEqualTo(BOM + HEADER_LINE
                + projectId + "," + januarySprint.getId() + ",Sprint 1,2026-01-05T08:00:00Z,2026-01-18T16:00:00Z,2,1,5\r\n"
                + projectId + "," + februarySprint.getId() + ",\"Release \"\"2.0\"\", hotfix\",2026-02-02T08:00:00Z,2026-02-15T16:00:00Z,1,1,8\r\n"
                + projectId + "," + aprilSprint.getId() + ",Sprint 3,2026-04-06T08:00:00Z,2026-04-19T16:00:00Z,0,0,0\r\n");
    }

    @Test
    void exportAppliesDateFilterAndReflectsItInFileName() throws Exception {
        MvcResult result = mvc.perform(get(EXPORT_URL, project.getId())
                        .param("from", "2026-01-01")
                        .param("to", "2026-02-01"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"sprint-comparison-project-" + project.getId()
                                + "_from-2026-01-01_to-2026-02-01.csv\""))
                .andReturn();

        assertThat(sprintIdsFromCsv(body(result))).containsExactly(januarySprint.getId());
    }

    @Test
    void exportContainsExactlyTheSameSprintsAsJsonComparisonForTheSameFilters() throws Exception {
        String json = mvc.perform(get(COMPARISON_URL, project.getId())
                        .param("from", "2026-01-15")
                        .param("to", "2026-02-10")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Integer> jsonSprintIds = JsonPath.read(json, "$.sprints[*].sprintId");

        MvcResult csv = mvc.perform(get(EXPORT_URL, project.getId())
                        .param("from", "2026-01-15")
                        .param("to", "2026-02-10"))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(jsonSprintIds).containsExactly(januarySprint.getId(), februarySprint.getId());
        assertThat(sprintIdsFromCsv(body(csv))).isEqualTo(jsonSprintIds);
    }

    @Test
    void exportOfProjectWithoutSprintsContainsHeaderOnly() throws Exception {
        Project emptyProject = saveProject("Empty project");

        MvcResult result = mvc.perform(get(EXPORT_URL, emptyProject.getId()))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn();

        assertThat(body(result)).isEqualTo(BOM + HEADER_LINE);
    }

    @Test
    void exportWithoutMatchingSprintsInDateRangeContainsHeaderOnly() throws Exception {
        MvcResult result = mvc.perform(get(EXPORT_URL, project.getId())
                        .param("from", "2027-01-01")
                        .param("to", "2027-12-31"))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(body(result)).isEqualTo(BOM + HEADER_LINE);
    }

    @Test
    void exportWithFromAfterToReturnsJsonError400EvenWhenClientAcceptsCsv() throws Exception {
        mvc.perform(get(EXPORT_URL, project.getId())
                        .param("from", "2026-03-31")
                        .param("to", "2026-01-01")
                        .accept(TEXT_CSV))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.error", is("INVALID_DATE_RANGE")))
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    void exportForUnknownProjectReturnsJsonError404EvenWhenClientAcceptsCsv() throws Exception {
        mvc.perform(get(EXPORT_URL, Integer.MAX_VALUE).accept(TEXT_CSV))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.error", is("PROJECT_NOT_FOUND")))
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    void exportWithInvalidDateFormatReturns400() throws Exception {
        mvc.perform(get(EXPORT_URL, project.getId()).param("from", "31-12-2026"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("VALIDATION_ERROR")))
                .andExpect(jsonPath("$.message", containsString("'from'")));
    }

    @Test
    void exportWithClosedSprintWithoutSnapshotReturns409InsteadOfFabricatedRow() throws Exception {
        saveSprint(project, "Closed without snapshot", "2026-05-04T08:00:00Z", "2026-05-17T16:00:00Z", true);

        mvc.perform(get(EXPORT_URL, project.getId()).accept(TEXT_CSV))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error", is("SPRINT_SNAPSHOT_NOT_FOUND")));
    }

    @Test
    void exportOfClosedSprintFinalizedWithEmptyScopeContainsRowWithZeros() throws Exception {
        Sprint emptyClosedSprint = saveSprint(project, "Closed with empty scope", "2026-05-04T08:00:00Z", "2026-05-17T16:00:00Z", true);
        emptyClosedSprint.setFinalSnapshotRecordedAt(ZonedDateTime.parse("2026-05-17T16:00:00Z"));
        sprintRepository.save(emptyClosedSprint);

        MvcResult result = mvc.perform(get(EXPORT_URL, project.getId())
                        .param("from", "2026-05-01")
                        .param("to", "2026-05-31")
                        .accept(TEXT_CSV))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andReturn();

        assertThat(body(result)).isEqualTo(BOM + HEADER_LINE
                + project.getId() + "," + emptyClosedSprint.getId()
                + ",Closed with empty scope,2026-05-04T08:00:00Z,2026-05-17T16:00:00Z,0,0,0\r\n");
    }

    private Project saveProject(String name) {
        return projectRepository.save(Project.builder()
                .name(name)
                .description("CSV export integration test")
                .sprints(new HashSet<>())
                .build());
    }

    private Sprint saveSprint(Project owner, String name, String start, String end, boolean done) {
        return sprintRepository.save(Sprint.builder()
                .name(name)
                .startDate(ZonedDateTime.parse(start))
                .endDate(end == null ? null : ZonedDateTime.parse(end))
                .project(owner)
                .sprintIssues(new HashSet<>())
                .active(false)
                .isDone(done)
                .build());
    }

    private void saveIssue(Sprint sprint, IssueStatus status, Integer estimation) {
        issueRepository.save(Issue.builder()
                .name("Issue in " + sprint.getName())
                .estimation(estimation)
                .issueStatus(status)
                .sprint(sprint)
                .build());
    }

    private void saveSnapshot(Sprint sprint, int issueId, boolean completed, Integer estimation) {
        sprintIssueSnapshotRepository.save(SprintIssueSnapshot.builder()
                .sprintId(sprint.getId())
                .issueId(issueId)
                .issueName("Snapshot issue " + issueId)
                .estimation(estimation)
                .completed(completed)
                .statusName(completed ? "DONE" : "TO_DO")
                .snapshotDate(sprint.getEndDate())
                .build());
    }

    private static String body(MvcResult result) {
        return new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }

    private static List<Integer> sprintIdsFromCsv(String csv) {
        return Arrays.stream(csv.split("\r\n"))
                .skip(1)
                .map(line -> Integer.valueOf(line.split(",")[1]))
                .toList();
    }
}