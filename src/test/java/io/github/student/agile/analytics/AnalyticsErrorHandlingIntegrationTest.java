
package io.github.student.agile.analytics;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.exception.handler.GlobalExceptionHandler;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.repository.ProjectRepository;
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
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.builder.UserBuilder.prepareAnotherUserMock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies that analytics endpoints preserve the analytics error contract
 * when both analytics and global exception handlers are active.
 */
@AutoConfigureMockMvc
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@Import(GlobalExceptionHandler.class)
@SpringBootTest(classes = TestConfiguration.class)
@Transactional
class AnalyticsErrorHandlingIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ProjectRepository projectRepository;

    @MockBean
    private UserService userService;

    @BeforeEach
    void setUp() {
        when(userService.getCurrentLoggedUser())
                .thenReturn(createCurrentLoggedInUser());
    }

    @Test
    void missingSprint_keeps404OfAnalyticsOnAllSprintEndpoints()
            throws Exception {

        for (String endpoint : new String[]{
                "report", "burndown", "burnup"}) {

            mvc.perform(get(
                            "/api/sprint/{id}/" + endpoint,
                            Integer.MAX_VALUE))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code")
                            .value("SPRINT_NOT_FOUND"))
                    .andExpect(jsonPath("$.error").doesNotExist());
        }
    }

    @Test
    void missingProject_keeps404OfAnalytics() throws Exception {

        mvc.perform(get(
                        "/api/scrum-project/{id}/sprint-comparison",
                        Integer.MAX_VALUE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code")
                        .value("PROJECT_NOT_FOUND"));
    }

    @Test
    void missingProject_csvKeeps404OfAnalytics() throws Exception {

        mvc.perform(get(
                        "/api/scrum-project/{id}/sprint-comparison/csv",
                        Integer.MAX_VALUE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code")
                        .value("PROJECT_NOT_FOUND"))
                .andExpect(header().doesNotExist(
                        HttpHeaders.CONTENT_DISPOSITION));
    }

    @Test
    void userOutsideTheProject_keeps403OfAnalytics() throws Exception {

        Project project = projectRepository.save(createProjectEntity());

        when(userService.getCurrentLoggedUser())
                .thenReturn(prepareAnotherUserMock());

        mvc.perform(get(
                        "/api/scrum-project/{id}/sprint-comparison",
                        project.getId()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code")
                        .value("ACCESS_DENIED"));
    }

    @Test
    void invalidSprintId_returns400OnAllSprintEndpoints()
            throws Exception {

        for (String endpoint : new String[]{
                "report", "burndown", "burnup"}) {

            String path = "/api/sprint/abc/" + endpoint;

            mvc.perform(get(path))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.code")
                            .value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.message").isString())
                    .andExpect(jsonPath("$.path").value(path))
                    .andExpect(jsonPath("$.trace").doesNotExist());
        }
    }

    @Test
    void invalidProjectId_comparisonReturns400() throws Exception {

        mvc.perform(get(
                        "/api/scrum-project/abc/sprint-comparison"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"));
    }

    @Test
    void invalidProjectId_csvReturns400() throws Exception {

        mvc.perform(get(
                        "/api/scrum-project/abc/sprint-comparison/csv"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"))
                .andExpect(header().doesNotExist(
                        HttpHeaders.CONTENT_DISPOSITION));
    }

    @Test
    void invalidFromDate_comparisonReturns400() throws Exception {

        Project project = projectRepository.save(createProjectEntity());

        mvc.perform(get(
                        "/api/scrum-project/{id}/sprint-comparison",
                        project.getId())
                        .param("from", "invalid-date"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"));
    }

    @Test
    void invalidToDate_comparisonReturns400() throws Exception {

        Project project = projectRepository.save(createProjectEntity());

        mvc.perform(get(
                        "/api/scrum-project/{id}/sprint-comparison",
                        project.getId())
                        .param("to", "invalid-date"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"));
    }

    @Test
    void invalidFromDate_csvReturns400() throws Exception {

        Project project = projectRepository.save(createProjectEntity());

        mvc.perform(get(
                        "/api/scrum-project/{id}/sprint-comparison/csv",
                        project.getId())
                        .param("from", "invalid-date"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"))
                .andExpect(header().doesNotExist(
                        HttpHeaders.CONTENT_DISPOSITION));
    }

    @Test
    void invalidToDate_csvReturns400() throws Exception {

        Project project = projectRepository.save(createProjectEntity());

        mvc.perform(get(
                        "/api/scrum-project/{id}/sprint-comparison/csv",
                        project.getId())
                        .param("to", "invalid-date"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"))
                .andExpect(header().doesNotExist(
                        HttpHeaders.CONTENT_DISPOSITION));
    }

    @Test
    void reversedDateRange_csvReturns400() throws Exception {

        Project project = projectRepository.save(createProjectEntity());

        mvc.perform(get(
                        "/api/scrum-project/{id}/sprint-comparison/csv",
                        project.getId())
                        .param("from", "2026-03-20")
                        .param("to", "2026-03-10"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(header().doesNotExist(
                        HttpHeaders.CONTENT_DISPOSITION));
    }
}
