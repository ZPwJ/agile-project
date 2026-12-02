package io.github.student.agile.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.dto.BurndownDTO;
import io.github.student.agile.resource.dto.BurndownPointDTO;
import io.github.student.agile.resource.dto.BurnupDTO;
import io.github.student.agile.resource.dto.BurnupPointDTO;
import io.github.student.agile.resource.dto.IssueDTO;
import io.github.student.agile.resource.dto.ProjectDTO;
import io.github.student.agile.resource.dto.SprintComparisonDTO;
import io.github.student.agile.resource.dto.SprintDTO;
import io.github.student.agile.resource.dto.SprintReportDTO;
import io.github.student.agile.resource.dto.SprintSummaryDTO;
import io.github.student.agile.resource.dto.request.IssueMRO;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.SprintEventReader;
import io.github.student.agile.security.JwtAuthConverter;
import io.github.student.agile.security.SecurityConfig;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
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

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.CODE_REVIEW;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_PROGRESS;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_TESTS;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.REMOVED;
import static io.github.student.agile.resource.dto.SprintReportDTO.Status.ACTIVE;
import static io.github.student.agile.resource.dto.SprintReportDTO.Status.COMPLETED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpHeaders.CONTENT_DISPOSITION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@EnableAutoConfiguration
@AutoConfigureMockMvc
@SpringBootTest(classes = {TestConfiguration.class, SecurityConfig.class, JwtAuthConverter.class},
        properties = {"jwt.auth.converter.resource-id=agile-project-server",
                "spring.datasource.url=jdbc:h2:mem:sprint-analytics;DB_CLOSE_DELAY=-1"})
class SprintAnalyticsIntegrationTest {

    private static final String OWNER = "analytics-owner";
    private static final String OUTSIDER = "analytics-outsider";
    private static final String SPRINT_REPORT = "/api/report/sprint/{sprintID}";
    private static final String COMPARISON = "/api/report/project/{projectID}/sprints";
    private static final String EXPORT = COMPARISON + "/export";
    private static final String CSV_HEADER =
            "projectID,sprintID,sprintName,startedAt,endedAt,completedIssueCount,uncompletedIssueCount,velocity\r\n";
    private static final String UNIT = "STORY_POINTS";
    private static final Instant START = Instant.parse("2026-11-28T10:00:00Z");
    private static final Instant DAY_END = Instant.parse("2026-11-28T23:59:59.999999999Z");
    private static final Instant NEXT_DAY = Instant.parse("2026-11-29T00:00:00Z");
    private static final Instant NOW = Instant.parse("2026-11-29T11:00:00Z");
    private static final Instant END = Instant.parse("2026-11-29T12:00:00Z");
    private static final long LARGE_VELOCITY = 2L * Integer.MAX_VALUE;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper json;
    @Autowired
    private SprintRepository sprints;
    @Autowired
    private IssueRepository issues;
    @Autowired
    private SprintEventReader eventReader;
    @Autowired
    private SprintIssueEventRepository events;
    @PersistenceContext
    private EntityManager entityManager;
    @MockBean
    private JwtDecoder jwtDecoder;
    @MockBean
    private Clock clock;

    @BeforeEach
    void setUp() {
        authenticate(OWNER);
        authenticate(OUTSIDER);
        when(clock.instant()).thenReturn(NOW);
    }

    @Test
    void analyticsAgreeAcrossTheSprintLifecycleAndItsPersistedHistory() throws Exception {
        int projectID = createProject(OWNER, "Analytics");
        String sprintName = "Sprint, \"żółć\"\r\nDzień drugi";
        int sprintID = createSprint(projectID, OWNER, sprintName);
        int first = createIssue(projectID, OWNER, "First", Integer.MAX_VALUE);
        int second = createIssue(projectID, OWNER, "Second", Integer.MAX_VALUE);
        int recycled = createIssue(projectID, OWNER, "Recycled", 2);
        int removed = createIssue(projectID, OWNER, "Removed after DONE", 7);
        int negative = createIssue(projectID, OWNER, "Negative", null);
        // Seed a legacy estimation without depending on the API accepting negative values.
        issues.findById(negative).orElseThrow().setEstimation(-3);
        issues.flush();
        int unestimated = createIssue(projectID, OWNER, "Unestimated", null);
        for (int issueID : List.of(first, second, recycled, removed, negative, unestimated)) {
            addIssue(sprintID, issueID, OWNER, START);
        }
        startSprint(sprintID, OWNER, START);

        completeIssue(removed, START.plusSeconds(60));
        removeIssue(sprintID, removed, START.plusSeconds(120));
        removeIssue(sprintID, recycled, START.plusSeconds(180));
        updateEstimation(recycled, "Recycled", 11);
        addIssue(sprintID, recycled, OWNER, NEXT_DAY);
        updateEstimation(first, "First", 1);
        completeIssue(first, NEXT_DAY.plusSeconds(60));
        completeIssue(second, NEXT_DAY.plusSeconds(120));

        entityManager.flush();
        entityManager.clear();
        SprintReportDTO active = read(get(SPRINT_REPORT, sprintID), OWNER, SprintReportDTO.class);
        assertEquals(new SprintReportDTO(sprintID, sprintName, projectID, ACTIVE, START, null,
                6, 2, 3, LARGE_VELOCITY, 11L, UNIT, true), active);
        assertCharts(sprintID, NOW);
        assertEquals(List.of(new SprintSummaryDTO(sprintID, sprintName, ACTIVE, START, null, 2, 3,
                        LARGE_VELOCITY, true)),
                read(dayFilter(get(COMPARISON, projectID)), OWNER, SprintComparisonDTO.class).sprints());

        stopSprint(projectID, OWNER, END);
        assertEquals(List.of("COMMITTED:-3"), historyFor(sprintID, negative));
        assertEquals(List.of("COMMITTED:2", "REMOVED:2", "ADDED:11"), historyFor(sprintID, recycled));
        assertEquals(List.of("COMMITTED:7", "COMPLETED:7", "REMOVED:7"), historyFor(sprintID, removed));
        assertEquals(List.of("COMMITTED:2147483647", "COMPLETED:2147483647"), historyFor(sprintID, first));

        // An event from older, inconsistent data exercises the end cutoff on every consumer.
        events.saveAndFlush(SprintIssueEvent.builder().sprintID(sprintID).issueID(first)
                .type(REMOVED).estimation(Integer.MAX_VALUE).occurredAt(END.plusSeconds(1)).build());
        entityManager.clear();

        SprintReportDTO completed = read(get(SPRINT_REPORT, sprintID), OWNER, SprintReportDTO.class);
        assertEquals(new SprintReportDTO(sprintID, sprintName, projectID, COMPLETED, START, END,
                6, 2, 3, LARGE_VELOCITY, 11L, UNIT, true), completed);
        assertCharts(sprintID, END);

        SprintComparisonDTO comparison = read(dayFilter(get(COMPARISON, projectID)), OWNER, SprintComparisonDTO.class);
        assertEquals(new SprintComparisonDTO(projectID, UNIT, List.of(
                new SprintSummaryDTO(sprintID, sprintName, COMPLETED, START, END, 2, 3, LARGE_VELOCITY, true))),
                comparison);
        assertEquals(comparison, read(get(COMPARISON, projectID), OWNER, SprintComparisonDTO.class));
        assertEquals(List.of(), read(get(COMPARISON, projectID).param("from", "2026-11-30"),
                OWNER, SprintComparisonDTO.class).sprints());

        assertCsv(dayFilter(get(EXPORT, projectID)), projectID, CSV_HEADER
                + "%d,%d,\"Sprint, \"\"żółć\"\"\r\nDzień drugi\",%s,%s,2,3,%d\r\n"
                        .formatted(projectID, sprintID, START, END, LARGE_VELOCITY));
    }

    @Test
    void missingHistoryAndKnownEmptyScopeRemainDistinctAcrossAnalytics() throws Exception {
        int projectID = createProject(OWNER, "History");
        int legacyID = createSprint(projectID, OWNER, "Legacy");
        // The current start operation always creates COMMITTED. Seed only the pre-migration sprint state.
        var legacy = sprints.findById(legacyID).orElseThrow();
        legacy.setActive(true);
        sprints.saveAndFlush(legacy);
        int legacyIssue = createIssue(projectID, OWNER, "Legacy issue", 5);
        addIssue(legacyID, legacyIssue, OWNER, START);
        stopSprint(projectID, OWNER, END);

        int emptyID = createSprint(projectID, OWNER, "Empty");
        int temporaryIssue = createIssue(projectID, OWNER, "Temporary issue", 2);
        addIssue(emptyID, temporaryIssue, OWNER, START);
        startSprint(emptyID, OWNER, START);
        removeIssue(emptyID, temporaryIssue, NEXT_DAY);
        stopSprint(projectID, OWNER, END);
        entityManager.flush();
        entityManager.clear();

        assertEquals(new SprintReportDTO(legacyID, "Legacy", projectID, COMPLETED, null, END,
                        null, null, null, null, null, UNIT, false),
                read(get(SPRINT_REPORT, legacyID), OWNER, SprintReportDTO.class));
        assertEquals(new SprintReportDTO(emptyID, "Empty", projectID, COMPLETED, START, END,
                        1, 0, 0, 0L, 0L, UNIT, true),
                read(get(SPRINT_REPORT, emptyID), OWNER, SprintReportDTO.class));
        assertEquals(new BurndownDTO(legacyID, UNIT, false, List.of()),
                read(get(SPRINT_REPORT + "/burndown", legacyID), OWNER, BurndownDTO.class));
        assertEquals(new BurnupDTO(legacyID, UNIT, false, List.of()),
                read(get(SPRINT_REPORT + "/burnup", legacyID), OWNER, BurnupDTO.class));
        assertEquals(new BurndownDTO(emptyID, UNIT, true, List.of(new BurndownPointDTO(START, 2L),
                        new BurndownPointDTO(DAY_END, 2L), new BurndownPointDTO(END, 0L))),
                read(get(SPRINT_REPORT + "/burndown", emptyID), OWNER, BurndownDTO.class));
        assertEquals(new BurnupDTO(emptyID, UNIT, true, List.of(new BurnupPointDTO(START, 0L, 2L),
                        new BurnupPointDTO(DAY_END, 0L, 2L), new BurnupPointDTO(END, 0L, 0L))),
                read(get(SPRINT_REPORT + "/burnup", emptyID), OWNER, BurnupDTO.class));

        SprintSummaryDTO empty = new SprintSummaryDTO(emptyID, "Empty", COMPLETED, START, END, 0, 0, 0L, true);
        SprintSummaryDTO unknown = new SprintSummaryDTO(legacyID, "Legacy", COMPLETED, null, END, null, null, null, false);
        assertEquals(List.of(empty, unknown), read(get(COMPARISON, projectID), OWNER, SprintComparisonDTO.class).sprints());
        assertEquals(List.of(empty), read(dayFilter(get(COMPARISON, projectID)), OWNER, SprintComparisonDTO.class).sprints());
        String emptyRow = "%d,%d,Empty,%s,%s,0,0,0\r\n".formatted(projectID, emptyID, START, END);
        assertCsv(get(EXPORT, projectID), projectID, CSV_HEADER + emptyRow
                + "%d,%d,Legacy,,%s,,,\r\n".formatted(projectID, legacyID, END));
        assertCsv(dayFilter(get(EXPORT, projectID)), projectID, CSV_HEADER + emptyRow);
    }

    @Test
    void analyticsKeepProjectAccessAndErrorCodesConsistent() throws Exception {
        int projectID = createProject(OWNER, "Private");
        int sprintID = createSprint(projectID, OWNER, "Planned");
        int otherProjectID = createProject(OUTSIDER, "Other");
        int otherSprintID = createSprint(otherProjectID, OUTSIDER, "Other sprint");
        int issueID = createIssue(otherProjectID, OUTSIDER, "Other issue", 3);
        addIssue(otherSprintID, issueID, OUTSIDER, START);
        startSprint(otherSprintID, OUTSIDER, START);

        for (String url : List.of(SPRINT_REPORT, SPRINT_REPORT + "/burndown", SPRINT_REPORT + "/burnup")) {
            request(get(url, -1), OWNER).andExpect(status().isNotFound());
            request(get(url, sprintID), OWNER).andExpect(status().isConflict());
            request(get(url, sprintID), OUTSIDER).andExpect(status().isForbidden());
            mvc.perform(get(url, sprintID)).andExpect(status().isUnauthorized());
        }
        for (String url : List.of(COMPARISON, EXPORT)) {
            request(get(url, -1), OWNER).andExpect(status().isNotFound());
            request(get(url, projectID).param("from", "2026-11-30").param("to", "2026-11-28"), OWNER)
                    .andExpect(status().isBadRequest());
            request(get(url, projectID), OUTSIDER).andExpect(status().isForbidden());
            mvc.perform(get(url, projectID)).andExpect(status().isUnauthorized());
        }
        assertEquals(List.of(), read(get(COMPARISON, projectID), OWNER, SprintComparisonDTO.class).sprints());
        assertCsv(get(EXPORT, projectID), projectID, CSV_HEADER);
        assertEquals(List.of(otherSprintID), read(get(COMPARISON, otherProjectID), OUTSIDER,
                SprintComparisonDTO.class).sprints().stream().map(SprintSummaryDTO::sprintID).toList());
    }

    private void assertCharts(int sprintID, Instant cutoff) throws Exception {
        assertEquals(new BurndownDTO(sprintID, UNIT, true, List.of(
                        new BurndownPointDTO(START, LARGE_VELOCITY + 9),
                        new BurndownPointDTO(DAY_END, LARGE_VELOCITY),
                        new BurndownPointDTO(cutoff, 11L))),
                read(get(SPRINT_REPORT + "/burndown", sprintID), OWNER, BurndownDTO.class));
        assertEquals(new BurnupDTO(sprintID, UNIT, true, List.of(
                        new BurnupPointDTO(START, 0L, LARGE_VELOCITY + 9),
                        new BurnupPointDTO(DAY_END, 0L, LARGE_VELOCITY),
                        new BurnupPointDTO(cutoff, LARGE_VELOCITY, LARGE_VELOCITY + 11))),
                read(get(SPRINT_REPORT + "/burnup", sprintID), OWNER, BurnupDTO.class));
    }

    private List<String> historyFor(int sprintID, int issueID) {
        return eventReader.findBySprintIDs(List.of(sprintID)).stream()
                .filter(event -> event.getIssueID() == issueID)
                .map(event -> event.getType() + ":" + event.getEstimation()).toList();
    }

    private int createProject(String username, String name) throws Exception {
        return create(post("/api/scrum-project"), ProjectDTO.builder().name(name).build(), username,
                ProjectDTO.class).getProjectID();
    }

    private int createSprint(int projectID, String username, String name) throws Exception {
        return create(post("/api/sprint"), SprintDTO.builder().projectID(projectID).name(name).build(), username,
                SprintDTO.class).getId();
    }

    private int createIssue(int projectID, String username, String name, Integer estimation) throws Exception {
        return create(post("/api/issue"), IssueMRO.builder().projectID(projectID).name(name).description(name)
                .estimation(estimation).build(), username, IssueDTO.class).getIssueID();
    }

    private void updateEstimation(int issueID, String name, int estimation) throws Exception {
        var issue = IssueMRO.builder().issueID(issueID).name(name).description(name).estimation(estimation).build();
        request(put("/api/issue").contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(issue)), OWNER)
                .andExpect(status().isOk());
    }

    private void startSprint(int sprintID, String username, Instant timestamp) throws Exception {
        mutateAt(patch("/api/sprint/start/{id}", sprintID), username, timestamp);
    }

    private void stopSprint(int projectID, String username, Instant timestamp) throws Exception {
        mutateAt(patch("/api/sprint/project/{id}/stop", projectID), username, timestamp);
    }

    private void addIssue(int sprintID, int issueID, String username, Instant timestamp) throws Exception {
        mutateAt(post("/api/sprint/{sprintID}/issue/{issueID}", sprintID, issueID), username, timestamp);
    }

    private void removeIssue(int sprintID, int issueID, Instant timestamp) throws Exception {
        mutateAt(delete("/api/sprint/{sprintID}/issue/delete/{issueID}", sprintID, issueID), OWNER, timestamp);
    }

    private void completeIssue(int issueID, Instant timestamp) throws Exception {
        for (var state : List.of(IN_PROGRESS, CODE_REVIEW, IN_TESTS, DONE)) {
            mutateAt(patch("/api/issue/{id}/status/{statusID}", issueID, state.getStatusID()), OWNER, timestamp);
        }
    }

    private void mutateAt(MockHttpServletRequestBuilder mutation, String username, Instant timestamp) throws Exception {
        // Lifecycle writers use Instant.now directly. Scope the fixed instant to the synchronous request.
        try (MockedStatic<Instant> time = mockStatic(Instant.class, CALLS_REAL_METHODS)) {
            time.when(Instant::now).thenReturn(timestamp);
            request(mutation, username).andExpect(status().isOk());
        }
    }

    private MockHttpServletRequestBuilder dayFilter(MockHttpServletRequestBuilder request) {
        return request.param("from", "2026-11-29").param("to", "2026-11-29");
    }

    private void assertCsv(MockHttpServletRequestBuilder export, int projectID, String expected) throws Exception {
        request(export.accept("text/csv"), OWNER).andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(header().string(CONTENT_DISPOSITION,
                        "attachment; filename=\"sprints-project-" + projectID + ".csv\""))
                .andExpect(content().bytes(expected.getBytes(StandardCharsets.UTF_8)));
    }

    private <T> T create(MockHttpServletRequestBuilder creation, Object body, String username,
                         Class<T> type) throws Exception {
        return json.readValue(request(creation.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body)),
                username).andExpect(status().isCreated()).andReturn().getResponse().getContentAsByteArray(), type);
    }

    private <T> T read(MockHttpServletRequestBuilder query, String username, Class<T> type) throws Exception {
        return json.readValue(request(query, username).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray(), type);
    }

    private ResultActions request(MockHttpServletRequestBuilder request, String username) throws Exception {
        return mvc.perform(request.header(AUTHORIZATION, "Bearer token-for-" + username));
    }

    private void authenticate(String username) {
        String token = "token-for-" + username;
        when(jwtDecoder.decode(token)).thenReturn(Jwt.withTokenValue(token)
                .header("alg", "RS256").subject(username).claim("preferred_username", username)
                .claim("resource_access", Map.of("agile-project-server", Map.of("roles", List.of("sm")))).build());
    }
}
