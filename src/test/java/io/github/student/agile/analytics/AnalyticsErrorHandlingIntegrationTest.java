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
import org.springframework.test.web.servlet.MockMvc;

import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.builder.UserBuilder.prepareAnotherUserMock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Both advices are active, as in the running application: the global one must not take over analytics errors.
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
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
    }

    @Test
    void missingSprint_keeps404OfAnalyticsOnAllSprintEndpoints() throws Exception {

        for (String endpoint : new String[]{"report", "burndown", "burnup"}) {
            mvc.perform(get("/api/sprint/{id}/" + endpoint, Integer.MAX_VALUE))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("SPRINT_NOT_FOUND"))
                    .andExpect(jsonPath("$.error").doesNotExist());
        }
    }

    @Test
    void missingProject_keeps404OfAnalytics() throws Exception {

        mvc.perform(get("/api/scrum-project/{id}/sprint-comparison", Integer.MAX_VALUE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT_NOT_FOUND"));
    }

    @Test
    void userOutsideTheProject_keeps403OfAnalytics() throws Exception {

        Project project = projectRepository.save(createProjectEntity());
        when(userService.getCurrentLoggedUser()).thenReturn(prepareAnotherUserMock());

        mvc.perform(get("/api/scrum-project/{id}/sprint-comparison", project.getId()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void invalidParameter_returnsValidationError() throws Exception {

        mvc.perform(get("/api/sprint/abc/report"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }
}
