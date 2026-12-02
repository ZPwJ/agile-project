package io.github.student.agile.integration;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.exception.GlobalExceptionHandler;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.repository.ProjectRepository;
import jakarta.transaction.Transactional;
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

import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.NO_ACTIVE_SPRINT_IN_PROJECT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Import(GlobalExceptionHandler.class)
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = TestConfiguration.class)
class GlobalExceptionHandlerIntegrationTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Test
    void notExistingProject_returns404WithApiErrorBody() throws Exception {
        mvc.perform(get("/api/sprint/active/{id}", -10))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.message", is(PROJECT_DOES_NOT_EXISTS)))
                .andExpect(jsonPath("$.timestamp", containsString("T"))) // ISO-8601, nie liczba
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    void businessRuleViolation_returns400() throws Exception {
        Project project = projectRepository.save(createProjectEntity());

        mvc.perform(patch("/api/sprint/project/{id}/stop", project.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", is(NO_ACTIVE_SPRINT_IN_PROJECT)));
    }

    @Test
    void wrongPathVariableType_returns400() throws Exception {
        mvc.perform(get("/api/sprint/active/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", containsString("abc")));
    }

    @Test
    void missingRequestParam_returns400() throws Exception {
        mvc.perform(get("/api/issue/product-backlog"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("projectID")));
    }

    @Test
    void invalidDateInBody_returns400() throws Exception {
        mvc.perform(post("/api/sprint")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"S1\",\"projectID\":1,\"startTime\":\"not-a-date\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", is("Malformed request body")));
    }

    @Test
    void sprintReport_notExistingSprint_returns404() throws Exception {
        mvc.perform(get("/api/analytics/sprints/{id}/report", -1))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}