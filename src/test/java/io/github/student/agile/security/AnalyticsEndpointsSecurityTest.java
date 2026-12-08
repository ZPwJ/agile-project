package io.github.student.agile.security;

import io.github.student.agile.resource.analytics.SprintComparisonCsvWriter;
import io.github.student.agile.resource.analytics.SprintComparisonExportServiceImpl;
import io.github.student.agile.resource.analytics.SprintComparisonService;
import io.github.student.agile.resource.analytics.SprintReportService;
import io.github.student.agile.resource.controller.ApiExceptionHandler;
import io.github.student.agile.resource.controller.IssueDictionaryRestController;
import io.github.student.agile.resource.controller.SprintAnalyticsRestController;
import io.github.student.agile.resource.controller.SprintComparisonRestController;
import io.github.student.agile.resource.dto.analytics.SprintComparisonRowDTO;
import io.github.student.agile.resource.dto.analytics.SprintReportDTO;
import io.github.student.agile.resource.service.IssuePriorityService;
import io.github.student.agile.resource.service.IssueStatusService;
import io.github.student.agile.resource.service.IssueTypeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;
import java.util.Map;

import static io.github.student.agile.builder.JwtBuilder.RESOURCE_ID;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ACCESS_DENIED;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.AUTHENTICATION_REQUIRED;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Access rules of {@code /api/analytics/**} (WNF-6) with the real {@link SecurityConfig} filter chain.
 *
 * <p>Tokens are mocked with spring-security-test; their {@code resource_access} roles go through the real
 * {@link JwtAuthConverter}, exactly like Keycloak tokens. {@code /api/dictionary} represents the rest of the API,
 * which only requires authentication.</p>
 */
@WebMvcTest(properties = "jwt.auth.converter.resource-id=" + RESOURCE_ID)
@ContextConfiguration(classes = {
        SecurityConfig.class,
        JwtAuthConverter.class,
        JsonAuthenticationEntryPoint.class,
        JsonAccessDeniedHandler.class,
        SprintAnalyticsRestController.class,
        SprintComparisonRestController.class,
        SprintComparisonExportServiceImpl.class,
        SprintComparisonCsvWriter.class,
        IssueDictionaryRestController.class,
        ApiExceptionHandler.class
})
class AnalyticsEndpointsSecurityTest {

    private static final String REPORT_URL = "/api/analytics/sprints/{sprintId}/report";
    private static final String PROJECT_SPRINTS_URL = "/api/analytics/projects/{projectId}/sprints";
    private static final String EXPORT_URL = "/api/analytics/projects/{projectId}/sprints/export.csv";
    private static final String DICTIONARY_URL = "/api/dictionary/type";
    private static final Integer SPRINT_ID = 7;
    private static final Integer PROJECT_ID = 3;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtAuthConverter jwtAuthConverter;

    @MockBean
    private JwtDecoder jwtDecoder;

    @MockBean
    private SprintReportService reportService;

    @MockBean
    private SprintComparisonService comparisonService;

    @MockBean
    private IssueTypeService issueTypeService;

    @MockBean
    private IssueStatusService issueStatusService;

    @MockBean
    private IssuePriorityService issuePriorityService;

    @BeforeEach
    void setUp() {
        when(reportService.getSprintReport(SPRINT_ID)).thenReturn(SprintReportDTO.builder()
                .sprintId(SPRINT_ID)
                .sprintName("Sprint 7")
                .unit("STORY_POINTS")
                .build());
        when(comparisonService.getProjectSprints(PROJECT_ID, null, null)).thenReturn(List.of(
                SprintComparisonRowDTO.builder().projectId(PROJECT_ID).sprintId(SPRINT_ID).sprintName("Sprint 7").build()));
        when(issueTypeService.getAllIssueTypes()).thenReturn(List.of());
    }

    // --- 401: no or invalid token ---

    @Test
    void report_withoutToken_returns401WithUniformBody() throws Exception {
        mvc.perform(get(REPORT_URL, SPRINT_ID))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.message", is(AUTHENTICATION_REQUIRED)))
                .andExpect(jsonPath("$.path", is("/api/analytics/sprints/7/report")));
        verifyNoInteractions(reportService);
    }

    @Test
    void report_withInvalidToken_returns401() throws Exception {
        when(jwtDecoder.decode("invalid-token")).thenThrow(new BadJwtException("Signed JWT rejected"));

        mvc.perform(get(REPORT_URL, SPRINT_ID).header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status", is(401)))
                .andExpect(jsonPath("$.message", is(AUTHENTICATION_REQUIRED)));
        verifyNoInteractions(reportService);
    }

    @Test
    void export_withoutToken_returns401() throws Exception {
        mvc.perform(get(EXPORT_URL, PROJECT_ID))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message", is(AUTHENTICATION_REQUIRED)));
        verifyNoInteractions(comparisonService);
    }

    // --- 403: authenticated without a team role ---

    @ParameterizedTest
    @ValueSource(strings = {"client_user", "client_admin"})
    void report_withoutTeamRole_returns403WithUniformBody(String role) throws Exception {
        mvc.perform(get(REPORT_URL, SPRINT_ID).with(tokenWithRoles(role)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.error", is("Forbidden")))
                .andExpect(jsonPath("$.message", is(ACCESS_DENIED)))
                .andExpect(jsonPath("$.path", is("/api/analytics/sprints/7/report")));
        verifyNoInteractions(reportService);
    }

    @Test
    void report_withNoRoles_returns403() throws Exception {
        mvc.perform(get(REPORT_URL, SPRINT_ID).with(tokenWithRoles()))
                .andExpect(status().isForbidden());
        verifyNoInteractions(reportService);
    }

    @Test
    void report_withTeamRoleOfAnotherClient_returns403() throws Exception {
        RequestPostProcessor token = jwt()
                .jwt(builder -> builder.claim("resource_access", Map.of("another-client", Map.of("roles", List.of("sm")))))
                .authorities(decodedJwt -> jwtAuthConverter.convert(decodedJwt).getAuthorities());

        mvc.perform(get(REPORT_URL, SPRINT_ID).with(token))
                .andExpect(status().isForbidden());
        verifyNoInteractions(reportService);
    }

    @Test
    void projectSprints_withoutTeamRole_returns403() throws Exception {
        mvc.perform(get(PROJECT_SPRINTS_URL, PROJECT_ID).with(tokenWithRoles("client_user")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", is(ACCESS_DENIED)))
                .andExpect(jsonPath("$.path", is("/api/analytics/projects/3/sprints")));
        verifyNoInteractions(comparisonService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"client_user", "client_admin"})
    void export_withoutTeamRole_returns403WithUniformBody(String role) throws Exception {
        mvc.perform(get(EXPORT_URL, PROJECT_ID).with(tokenWithRoles(role)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(header().doesNotExist(HttpHeaders.CONTENT_DISPOSITION))
                .andExpect(jsonPath("$.status", is(403)))
                .andExpect(jsonPath("$.message", is(ACCESS_DENIED)))
                .andExpect(jsonPath("$.path", is("/api/analytics/projects/3/sprints/export.csv")));
        verifyNoInteractions(comparisonService);
    }

    @Test
    void nonExistingAnalyticsEndpoint_withoutTeamRole_returns403BeforeRouting() throws Exception {
        mvc.perform(get("/api/analytics/does-not-exist").with(tokenWithRoles("client_user")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", is(ACCESS_DENIED)));
    }

    // --- 200: team roles ---

    @ParameterizedTest
    @ValueSource(strings = {"sm", "po", "dev"})
    void report_withTeamRole_returns200(String role) throws Exception {
        mvc.perform(get(REPORT_URL, SPRINT_ID).with(tokenWithRoles(role)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId", is(SPRINT_ID)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"sm", "po", "dev"})
    void projectSprints_withTeamRole_returns200(String role) throws Exception {
        mvc.perform(get(PROJECT_SPRINTS_URL, PROJECT_ID).with(tokenWithRoles(role)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sprintId", is(SPRINT_ID)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"sm", "po", "dev"})
    void export_withTeamRole_returns200WithCsvFile(String role) throws Exception {
        mvc.perform(get(EXPORT_URL, PROJECT_ID).with(tokenWithRoles(role)))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"sprint-comparison-project-3.csv\""));
    }

    @Test
    void report_withTeamRoleAndClientUser_returns200() throws Exception {
        // roles of the developer@agile.local account from realm-export.json
        mvc.perform(get(REPORT_URL, SPRINT_ID).with(tokenWithRoles("dev", "client_user")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId", is(SPRINT_ID)));
    }

    // --- rest of the API: authentication only, unchanged ---

    @Test
    void otherEndpoint_withClientUserOnly_returns200() throws Exception {
        mvc.perform(get(DICTIONARY_URL).with(tokenWithRoles("client_user")))
                .andExpect(status().isOk());
    }

    @Test
    void otherEndpoint_withoutToken_returns401() throws Exception {
        mvc.perform(get(DICTIONARY_URL))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message", is(AUTHENTICATION_REQUIRED)));
    }

    /** Token with the given roles of the {@code agile-project-server} client, mapped by the real converter. */
    private RequestPostProcessor tokenWithRoles(String... roles) {
        return jwt()
                .jwt(builder -> builder.claim("resource_access", Map.of(RESOURCE_ID, Map.of("roles", List.of(roles)))))
                .authorities(token -> jwtAuthConverter.convert(token).getAuthorities());
    }
}
