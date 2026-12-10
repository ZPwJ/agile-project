package io.github.student.agile.integration;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.common.exception.GlobalExceptionHandler;
import io.github.student.agile.issue.Estimation;
import io.github.student.agile.issue.EstimationUnit;
import io.github.student.agile.issue.Issue;
import io.github.student.agile.project.Project;
import io.github.student.agile.sprint.Sprint;
import io.github.student.agile.issue.IssueRepository;
import io.github.student.agile.dictionary.IssueStatusRepository;
import io.github.student.agile.project.ProjectRepository;
import io.github.student.agile.sprint.SprintRepository;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

import java.time.ZonedDateTime;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithSprint;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.dictionary.IssueStatusID.DONE;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Import(GlobalExceptionHandler.class)
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = TestConfiguration.class)
class SprintAnalyticsRestControllerIntegrationTest {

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

    @Test
    void sprintReport_returns200WithReportBody() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        Sprint sprint = sprintRepository.save(createSprintEntity(project, Boolean.TRUE));
        Issue done = createIssueEntityWithSprint(sprint);
        done.setIssueStatus(issueStatusRepository.findById(DONE.getStatusID()).orElseThrow());
        done.setEstimation(Estimation.of(5, EstimationUnit.STORY_POINTS));
        issueRepository.save(done);

        mvc.perform(get("/api/analytics/sprints/{id}/report", sprint.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(sprint.getId())))
                .andExpect(jsonPath("$.projectId", is(project.getId())))
                .andExpect(jsonPath("$.doneCount", is(1)))
                .andExpect(jsonPath("$.notDoneCount", is(0)))
                .andExpect(jsonPath("$.velocity", is(5)))
                .andExpect(jsonPath("$.unit", is("STORY_POINTS")));
    }

    @Test
    void sprintReport_nonNumericId_returns400() throws Exception {
        mvc.perform(get("/api/analytics/sprints/{id}/report", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", containsString("abc")));
    }

    @Test
    void sprintBurndown_returns200WithUnitAndPoints() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        Sprint sprint = sprintRepository.save(createSprintEntity(project, Boolean.TRUE));
        Issue issue = createIssueEntityWithSprint(sprint);
        issue.setIssueStatus(issueStatusRepository.findById(DONE.getStatusID()).orElseThrow());
        issue.setEstimation(Estimation.of(5, EstimationUnit.STORY_POINTS));
        issueRepository.save(issue);

        mvc.perform(get("/api/analytics/sprints/{id}/burndown", sprint.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unit", is("STORY_POINTS")))
                .andExpect(jsonPath("$.points[0].date").isString())
                .andExpect(jsonPath("$.points[0].remaining", is(5)));
    }

    @Test
    void sprintBurndown_unknownSprint_returns404() throws Exception {
        mvc.perform(get("/api/analytics/sprints/{id}/burndown", -1))
                .andExpect(status().isNotFound());
    }

    @Test
    void sprintBurndown_nonNumericId_returns400() throws Exception {
        mvc.perform(get("/api/analytics/sprints/{id}/burndown", "abc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void sprintBurnup_returns200WithUnitAndPoints_scopeNullWithoutHistory() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        Sprint sprint = sprintRepository.save(createSprintEntity(project, Boolean.TRUE));
        Issue issue = createIssueEntityWithSprint(sprint);
        issue.setIssueStatus(issueStatusRepository.findById(DONE.getStatusID()).orElseThrow());
        issue.setEstimation(Estimation.of(5, EstimationUnit.STORY_POINTS));
        issueRepository.save(issue);

        mvc.perform(get("/api/analytics/sprints/{id}/burnup", sprint.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unit", is("STORY_POINTS")))
                .andExpect(jsonPath("$.points[0].date").isString())
                .andExpect(jsonPath("$.points[0].completed", is(5)))
                .andExpect(jsonPath("$.points[0].totalScope", nullValue()));
    }

    @Test
    void sprintBurnup_unknownSprint_returns404() throws Exception {
        mvc.perform(get("/api/analytics/sprints/{id}/burnup", -1))
                .andExpect(status().isNotFound());
    }

    @Test
    void sprintBurnup_nonNumericId_returns400() throws Exception {
        mvc.perform(get("/api/analytics/sprints/{id}/burnup", "abc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void compareProjectSprints_returns200WithComparisonAndDateFilter() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        ZonedDateTime base = ZonedDateTime.of(2026, 4, 1, 10, 0, 0, 0, ZonedDateTime.now().getZone());

        Sprint s1 = createSprintEntity(project, Boolean.FALSE);
        s1.setName("Sprint April");
        s1.setStartDate(base);
        s1.setEndDate(base.plusDays(7));
        s1 = sprintRepository.save(s1);

        Issue done = createIssueEntityWithSprint(s1);
        done.setIssueStatus(issueStatusRepository.findById(DONE.getStatusID()).orElseThrow());
        done.setEstimation(Estimation.of(6, EstimationUnit.STORY_POINTS));
        issueRepository.save(done);

        Sprint s2 = createSprintEntity(project, Boolean.FALSE);
        s2.setName("Sprint May");
        s2.setStartDate(base.plusMonths(1));
        s2.setEndDate(base.plusMonths(1).plusDays(7));
        sprintRepository.save(s2);

        mvc.perform(get("/api/analytics/projects/{projectId}/sprint-comparison", project.getId())
                        .param("from", "2026-04-01")
                        .param("to", "2026-04-15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId", is(project.getId())))
                .andExpect(jsonPath("$.sprintCount", is(1)))
                .andExpect(jsonPath("$.totalVelocity", is(6)))
                .andExpect(jsonPath("$.sprints", hasSize(1)))
                .andExpect(jsonPath("$.sprints[0].sprintName", is("Sprint April")))
                .andExpect(jsonPath("$.sprints[0].unit", is("STORY_POINTS")));
    }

    @Test
    void compareProjectSprints_invalidDateRange_returns400() throws Exception {
        Project project = projectRepository.save(createProjectEntity());

        mvc.perform(get("/api/analytics/projects/{projectId}/sprint-comparison", project.getId())
                        .param("from", "2026-05-10")
                        .param("to", "2026-05-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    void compareProjectSprints_invalidDateFormat_returns400() throws Exception {
        Project project = projectRepository.save(createProjectEntity());

        mvc.perform(get("/api/analytics/projects/{projectId}/sprint-comparison", project.getId())
                        .param("from", "not-a-date"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void compareProjectSprints_unknownProject_returns404() throws Exception {
        mvc.perform(get("/api/analytics/projects/{projectId}/sprint-comparison", -1))
                .andExpect(status().isNotFound());
    }

    @Test
    void exportSprintReport_returns200CsvAttachment() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        Sprint sprint = sprintRepository.save(createSprintEntity(project, Boolean.TRUE));
        Issue done = createIssueEntityWithSprint(sprint);
        done.setIssueStatus(issueStatusRepository.findById(DONE.getStatusID()).orElseThrow());
        done.setEstimation(Estimation.of(5, EstimationUnit.STORY_POINTS));
        issueRepository.save(done);

        mvc.perform(get("/api/analytics/sprints/{sprintId}/report/export", sprint.getId())
                        .param("format", "csv"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"sprint-" + sprint.getId() + "-report.csv\""))
                .andExpect(content().string(containsString("sprintId,sprintName,projectId")))
                .andExpect(content().string(containsString(",1,0,5,0,STORY_POINTS")));
    }

    @Test
    void exportSprintReport_unsupportedFormat_returns400() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        Sprint sprint = sprintRepository.save(createSprintEntity(project, Boolean.TRUE));

        mvc.perform(get("/api/analytics/sprints/{sprintId}/report/export", sprint.getId())
                        .param("format", "xml"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Unsupported export format")));
    }

    @Test
    void exportProjectSprintComparison_returns200CsvAttachment() throws Exception {
        Project project = projectRepository.save(createProjectEntity());
        Sprint sprint = sprintRepository.save(createSprintEntity(project, Boolean.TRUE));

        mvc.perform(get("/api/analytics/projects/{projectId}/sprint-comparison/export", project.getId()))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"project-" + project.getId() + "-sprint-comparison.csv\""))
                .andExpect(content().string(containsString("sprintId,sprintName,projectId,startDate")))
                .andExpect(content().string(containsString("," + project.getId() + ",")));
    }
}