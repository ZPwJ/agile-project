package io.github.student.agile.integration;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.security.JwtAuthConverter;
import io.github.student.agile.security.SecurityConfig;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.EMPTY_SPRINT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.NEGATIVE_ESTIMATION;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Error responses of the existing endpoints after introducing the global exception handler.
 * Every error has the same JSON body: timestamp, status, error, message and path, without internal details.
 */
@Transactional
@EnableAutoConfiguration
@AutoConfigureMockMvc
@SpringBootTest(classes = {TestConfiguration.class, SecurityConfig.class, JwtAuthConverter.class},
        properties = "jwt.auth.converter.resource-id=agile-project-server")
class ApiErrorResponseIntegrationTest {

    private static final int MISSING_ID = 999_999;
    private static final String ISO_INSTANT = "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ProjectRepository projects;
    @Autowired
    private SprintRepository sprints;
    @MockBean
    private JwtDecoder jwtDecoder;

    private Project project;

    @BeforeEach
    void setUp() {
        project = projects.save(Project.builder().name("G3").projectOwner("owner").userIDs(Set.of("member")).build());
    }

    @Test
    void missingIssueReturns404WithUnifiedBody() throws Exception {
        perform(get("/api/issue/details/{id}", MISSING_ID), "member")
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp").value(matchesPattern(ISO_INSTANT)))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value(ISSUE_DOES_NOT_EXISTS))
                .andExpect(jsonPath("$.path").value("/api/issue/details/" + MISSING_ID))
                .andExpect(jsonPath("$.trace").doesNotExist())
                .andExpect(jsonPath("$.exception").doesNotExist());
    }

    @Test
    void missingSprintReturns404() throws Exception {
        perform(patch("/api/sprint/start/{id}", MISSING_ID), "owner")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(SPRINT_DOES_NOT_EXISTS));
    }

    @Test
    void nonNumericPathVariableReturns400() throws Exception {
        perform(get("/api/issue/details/{id}", "abc"), "member")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Invalid value 'abc' for parameter 'id'"))
                .andExpect(jsonPath("$.path").value("/api/issue/details/abc"));
    }

    @Test
    void malformedJsonReturns400WithoutParserDetails() throws Exception {
        perform(post("/api/issue").contentType(MediaType.APPLICATION_JSON).content("{\"name\": "), "member")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed request body"))
                .andExpect(content().string(not(containsString("jackson"))));
    }

    @Test
    void negativeEstimationReturns400() throws Exception {
        String body = """
                {"name": "Issue", "description": "Description", "estimation": -1, "projectID": %d}
                """.formatted(project.getId());

        perform(post("/api/issue").contentType(MediaType.APPLICATION_JSON).content(body), "member")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(NEGATIVE_ESTIMATION));
    }

    @Test
    void invalidReportDateReturns400InTheSameFormat() throws Exception {
        perform(get("/api/report/project/{id}/sprints", project.getId()).param("from", "2026-13-01"), "member")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Invalid date 'from': '2026-13-01'. Expected format YYYY-MM-DD"))
                .andExpect(jsonPath("$.path").value("/api/report/project/" + project.getId() + "/sprints"));
    }

    @Test
    void startingAnEmptySprintReturns409() throws Exception {
        Sprint sprint = sprints.save(Sprint.builder().project(project).name("Empty").active(false).isDone(false)
                .sprintIssues(new HashSet<>()).build());

        perform(patch("/api/sprint/start/{id}", sprint.getId()), "owner")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value(EMPTY_SPRINT));
    }

    @Test
    void missingRoleReturns403FromPreAuthorize() throws Exception {
        perform(post("/api/scrum-project").contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"P\"}"),
                "member")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value("Access denied"));
    }

    @Test
    void unsupportedMethodReturns405() throws Exception {
        perform(delete("/api/issue"), "member")
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.path").value("/api/issue"));
    }

    private ResultActions perform(MockHttpServletRequestBuilder request, String username) throws Exception {
        String token = "token-for-" + username;
        when(jwtDecoder.decode(token)).thenReturn(Jwt.withTokenValue(token)
                .header("alg", "RS256").subject(username).claim("preferred_username", username)
                .claim("resource_access", Map.of("agile-project-server", Map.of("roles", List.of("dev"))))
                .build());
        return mvc.perform(request.header(AUTHORIZATION, "Bearer " + token));
    }
}
