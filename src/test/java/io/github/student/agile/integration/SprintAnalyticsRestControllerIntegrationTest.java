package io.github.student.agile.integration;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.exception.GlobalExceptionHandler;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithSprint;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
        done.setEstimation(5);
        issueRepository.save(done);

        mvc.perform(get("/api/analytics/sprints/{id}/report", sprint.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(sprint.getId())))
                .andExpect(jsonPath("$.projectId", is(project.getId())))
                .andExpect(jsonPath("$.doneCount", is(1)))
                .andExpect(jsonPath("$.notDoneCount", is(0)))
                .andExpect(jsonPath("$.velocity", is(5)));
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
        issue.setEstimation(5);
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
        issue.setEstimation(5);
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
}