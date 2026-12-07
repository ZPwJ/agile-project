package io.github.student.agile.integration;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.UserService;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.ZonedDateTime;

import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = TestConfiguration.class)
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@AutoConfigureMockMvc
@Transactional
class ProjectSprintReportFilterIntegrationTest {

    @Autowired private MockMvc mvc;
    @Autowired private ProjectRepository projectRepository;
    @Autowired private SprintRepository sprintRepository;
    @MockBean private UserService userService;

    private Project project;

    @BeforeEach
    void setUp() {
        project = projectRepository.save(createProjectEntity());

        Sprint includedSprint = createSprintEntity(project, false);
        includedSprint.setStartDate(ZonedDateTime.parse("2025-01-15T12:00:00Z"));
        sprintRepository.save(includedSprint);

        Sprint outsideDateRange = createSprintEntity(project, false);
        outsideDateRange.setStartDate(ZonedDateTime.parse("2025-02-01T00:00:00Z"));
        sprintRepository.save(outsideDateRange);

        Project otherProject = projectRepository.save(createProjectEntity());
        Sprint otherProjectSprint = createSprintEntity(otherProject, false);
        otherProjectSprint.setStartDate(ZonedDateTime.parse("2025-01-20T12:00:00Z"));
        sprintRepository.save(otherProjectSprint);
    }

    @Test
    void returnsReportsWithoutDateFilters() throws Exception {
        mvc.perform(get("/api/analytics/project/{projectId}/sprints", project.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].startTime").value("2025-01-15T12:00:00Z"))
                .andExpect(jsonPath("$[1].startTime").value("2025-02-01T00:00:00Z"));
    }

    @Test
    void filtersReportsWithEitherDateBound() throws Exception {
        mvc.perform(get("/api/analytics/project/{projectId}/sprints", project.getId())
                        .param("startDateFrom", "2025-02-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].startTime").value("2025-02-01T00:00:00Z"));
        mvc.perform(get("/api/analytics/project/{projectId}/sprints", project.getId())
                        .param("startDateTo", "2025-01-15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].startTime").value("2025-01-15T12:00:00Z"));
    }

    @Test
    void filtersReportsByProjectAndInclusiveStartDateRange() throws Exception {
        mvc.perform(get("/api/analytics/project/{projectId}/sprints", project.getId())
                        .param("startDateFrom", "2025-01-01")
                        .param("startDateTo", "2025-01-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].projectId").value(project.getId()))
                .andExpect(jsonPath("$[0].startTime").value("2025-01-15T12:00:00Z"));
    }

    @Test
    void returnsReadableBadRequestForReversedDateRange() throws Exception {
        mvc.perform(get("/api/analytics/project/{projectId}/sprints", project.getId())
                        .param("startDateFrom", "2025-02-01")
                        .param("startDateTo", "2025-01-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("startDateFrom must be on or before startDateTo"));
    }

    @Test
    void rejectsMalformedDateParameter() throws Exception {
        mvc.perform(get("/api/analytics/project/{projectId}/sprints", project.getId())
                        .param("startDateFrom", "not-a-date"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Invalid value for parameter 'startDateFrom'"));
    }
}
