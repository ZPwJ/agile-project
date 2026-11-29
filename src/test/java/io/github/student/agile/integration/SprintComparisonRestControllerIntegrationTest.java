package io.github.student.agile.integration;

import com.jayway.jsonpath.JsonPath;
import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.domain.dictionary.SprintIssueEventType;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.security.JwtAuthConverter;
import io.github.student.agile.security.SecurityConfig;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMMITTED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMPLETED;
import static org.hamcrest.Matchers.contains;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpHeaders.CONTENT_DISPOSITION;
import static org.springframework.http.HttpHeaders.CONTENT_TYPE;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@EnableAutoConfiguration
@AutoConfigureMockMvc
@SpringBootTest(classes = {TestConfiguration.class, SecurityConfig.class, JwtAuthConverter.class},
        properties = {"jwt.auth.converter.resource-id=agile-project-server",
                "spring.jpa.properties.hibernate.generate_statistics=true"})
class SprintComparisonRestControllerIntegrationTest {

    private static final String URL = "/api/report/project/{projectID}/sprints";
    private static final String EXPORT_URL = URL + "/export";
    private static final String CSV_HEADER =
            "projectID,sprintID,sprintName,startedAt,endedAt,completedIssueCount,uncompletedIssueCount,velocity\r\n";
    private static final Instant START = Instant.parse("2026-11-28T10:00:00Z");
    private static final Instant NOW = Instant.parse("2026-12-20T12:00:00Z");
    private static final long DAY = 86_400;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ProjectRepository projects;
    @Autowired
    private SprintRepository sprints;
    @Autowired
    private SprintIssueEventRepository events;
    @Autowired
    private EntityManagerFactory entityManagerFactory;
    @PersistenceContext
    private EntityManager entityManager;
    @MockBean
    private JwtDecoder jwtDecoder;
    @MockBean
    private Clock clock;

    private Project project;

    @BeforeEach
    void setUp() {
        when(clock.instant()).thenReturn(NOW);
        project = saveProject("G3", "owner", "member");
    }

    @Test
    void dateFilterKeepsSprintsOverlappingTheRangeIncludingBoundaryDaysAndTheActiveSprint() throws Exception {
        Sprint endsOnFromDay = saveSprint(project, "Ends 1 Nov", false, true,
                Instant.parse("2026-10-18T08:00:00Z"), Instant.parse("2026-11-01T16:00:00Z"));
        saveSprint(project, "Ends 31 Oct", false, true,
                Instant.parse("2026-10-18T08:00:00Z"), Instant.parse("2026-10-31T23:59:59Z"));
        Sprint active = saveSprint(project, "Active", true, false, Instant.parse("2026-11-20T08:00:00Z"), null);
        Sprint startsOnToDay = saveSprint(project, "Starts 30 Nov", false, true,
                Instant.parse("2026-11-30T08:00:00Z"), Instant.parse("2026-12-14T16:00:00Z"));
        saveSprint(project, "Starts 1 Dec", false, true,
                Instant.parse("2026-12-01T00:00:00Z"), Instant.parse("2026-12-14T16:00:00Z"));
        saveSprint(project, "Legacy", false, true, null, Instant.parse("2026-11-15T16:00:00Z"));
        Project other = saveProject("Other", "other-owner", "member");
        saveSprint(other, "Other project", false, true,
                Instant.parse("2026-11-03T08:00:00Z"), Instant.parse("2026-11-17T16:00:00Z"));

        compare(project.getId(), "member", "from", "2026-11-01", "to", "2026-11-30")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectID").value(project.getId()))
                .andExpect(jsonPath("$.sprints[*].sprintID",
                        contains(endsOnFromDay.getId(), active.getId(), startsOnToDay.getId())));
    }

    @Test
    void invalidDateReturns400WithReadableReason() throws Exception {
        compare(project.getId(), "member", "from", "abc")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid date 'from': 'abc'. Expected format YYYY-MM-DD"));
    }

    @Test
    void exportReturnsCsvAttachmentWithEscapedNamesAndFilteredSprints() throws Exception {
        Sprint tricky = saveSprint(project, "Sprint, \"beta\"\ndruga linia", false, true,
                Instant.parse("2026-11-02T08:00:00Z"), Instant.parse("2026-11-16T16:00:00Z"));
        record(tricky, 1, COMMITTED, 3, Instant.parse("2026-11-02T08:00:00Z"));
        record(tricky, 2, COMMITTED, 5, Instant.parse("2026-11-02T08:00:00Z"));
        record(tricky, 1, COMPLETED, 3, Instant.parse("2026-11-03T08:00:00Z"));
        Sprint active = saveSprint(project, "Active", true, false, Instant.parse("2026-11-20T08:00:00Z"), null);
        saveSprint(project, "October", false, true,
                Instant.parse("2026-10-01T08:00:00Z"), Instant.parse("2026-10-15T16:00:00Z"));

        compareExport(project.getId(), "member", "from", "2026-11-01", "to", "2026-11-30")
                .andExpect(status().isOk())
                .andExpect(header().string(CONTENT_TYPE, "text/csv;charset=UTF-8"))
                .andExpect(header().string(CONTENT_DISPOSITION,
                        "attachment; filename=\"sprints-project-" + project.getId() + ".csv\""))
                .andExpect(content().string(CSV_HEADER
                        + "%d,%d,\"Sprint, \"\"beta\"\"\ndruga linia\",2026-11-02T08:00:00Z,2026-11-16T16:00:00Z,1,1,3\r\n"
                        .formatted(project.getId(), tricky.getId())
                        + "%d,%d,Active,2026-11-20T08:00:00Z,,,,\r\n".formatted(project.getId(), active.getId())));
    }

    @Test
    void exportListsTheSameSprintsAsTheComparisonForTheSameFilter() throws Exception {
        for (int day = 1; day <= 28; day += 3) {
            Instant start = Instant.parse("2026-10-%02dT08:00:00Z".formatted(day)).plusSeconds(20 * DAY);
            Sprint sprint = saveSprint(project, "Sprint " + day, false, true, start, start.plusSeconds(2 * DAY));
            record(sprint, day, COMMITTED, day, start);
            record(sprint, day, COMPLETED, day, start.plusSeconds(DAY));
        }
        String[] filter = {"from", "2026-11-05", "to", "2026-11-20"};

        String json = compare(project.getId(), "member", filter).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String csv = compareExport(project.getId(), "member", filter).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        List<Integer> jsonIDs = JsonPath.read(json, "$.sprints[*].sprintID");
        List<Number> jsonVelocities = JsonPath.read(json, "$.sprints[*].velocity");
        List<String[]> rows = csv.lines().skip(1).map(line -> line.split(",")).toList();
        assertEquals(jsonIDs, rows.stream().map(row -> Integer.valueOf(row[1])).toList());
        assertEquals(jsonVelocities.stream().map(Number::longValue).toList(),
                rows.stream().map(row -> Long.valueOf(row[7])).toList());
        assertTrue(jsonIDs.size() > 1 && jsonIDs.size() < 10, "the filter must keep some sprints and drop others");
    }

    @Test
    void exportOfEmptyComparisonContainsOnlyTheHeader() throws Exception {
        saveSprint(project, "Planned", false, false, null, null);

        compareExport(project.getId(), "owner").andExpect(status().isOk())
                .andExpect(header().string(CONTENT_TYPE, "text/csv;charset=UTF-8"))
                .andExpect(content().string(CSV_HEADER));
    }

    @Test
    void exportReportsTheSameErrorsAsTheComparison() throws Exception {
        compareExport(project.getId(), "member", "from", "abc")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid date 'from': 'abc'. Expected format YYYY-MM-DD"));
        compareExport(-1, "member").andExpect(status().isNotFound());
        compareExport(project.getId(), "outsider").andExpect(status().isForbidden());
        mvc.perform(get(EXPORT_URL, project.getId())).andExpect(status().isUnauthorized());
    }

    @Test
    void fromLaterThanToReturns400WithReadableReason() throws Exception {
        compare(project.getId(), "member", "from", "2026-12-01", "to", "2026-11-01")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("'from' (2026-12-01) must not be later than 'to' (2026-11-01)"));
    }

    @Test
    void listsOnlyStartedSprintsOfTheProjectInStableOrder() throws Exception {
        // Saved out of chronological order, so the result order comes from the query.
        Sprint legacy = saveSprint(project, "Legacy", false, true, null, at(1));
        Sprint active = saveSprint(project, "Active", true, false, at(6), null);
        record(active, 40, COMMITTED, 5, at(6));
        record(active, 40, COMPLETED, 5, at(7));
        Sprint first = saveSprint(project, "First", false, true, at(0), at(2));
        record(first, 10, COMMITTED, 3, at(0));
        record(first, 11, COMMITTED, 5, at(0));
        record(first, 10, COMPLETED, 3, at(1));
        Sprint nothingDone = saveSprint(project, "Nothing done", false, true, at(3), at(5));
        record(nothingDone, 20, COMMITTED, 2, at(3));
        Sprint sameStart = saveSprint(project, "Same start", false, true, at(3), at(5));
        record(sameStart, 30, COMMITTED, 1, at(3));
        record(sameStart, 30, COMPLETED, 1, at(4));
        saveSprint(project, "Not started", false, false, null, null);
        Project other = saveProject("Other", "other-owner", "member");
        Sprint otherSprint = saveSprint(other, "Other sprint", false, true, at(0), at(2));
        record(otherSprint, 50, COMMITTED, 8, at(0));
        record(otherSprint, 50, COMPLETED, 8, at(1));

        compare(project.getId(), "member").andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "projectID": %d, "unit": "STORY_POINTS",
                          "sprints": [
                            {"sprintID": %d, "sprintName": "First", "status": "COMPLETED",
                             "startedAt": "%s", "endedAt": "%s",
                             "completedIssueCount": 1, "uncompletedIssueCount": 1, "velocity": 3,
                             "historyAvailable": true},
                            {"sprintID": %d, "sprintName": "Nothing done", "status": "COMPLETED",
                             "startedAt": "%s", "endedAt": "%s",
                             "completedIssueCount": 0, "uncompletedIssueCount": 1, "velocity": 0,
                             "historyAvailable": true},
                            {"sprintID": %d, "sprintName": "Same start", "status": "COMPLETED",
                             "startedAt": "%s", "endedAt": "%s",
                             "completedIssueCount": 1, "uncompletedIssueCount": 0, "velocity": 1,
                             "historyAvailable": true},
                            {"sprintID": %d, "sprintName": "Active", "status": "ACTIVE",
                             "startedAt": "%s", "endedAt": null,
                             "completedIssueCount": 1, "uncompletedIssueCount": 0, "velocity": 5,
                             "historyAvailable": true},
                            {"sprintID": %d, "sprintName": "Legacy", "status": "COMPLETED",
                             "startedAt": null, "endedAt": "%s",
                             "completedIssueCount": null, "uncompletedIssueCount": null, "velocity": null,
                             "historyAvailable": false}
                          ]
                        }
                        """.formatted(project.getId(),
                        first.getId(), at(0), at(2),
                        nothingDone.getId(), at(3), at(5),
                        sameStart.getId(), at(3), at(5),
                        active.getId(), at(6),
                        legacy.getId(), at(1)), true));
    }

    @Test
    void projectWithoutStartedSprintsReturnsAnEmptyList() throws Exception {
        saveSprint(project, "Planned", false, false, null, null);

        compare(project.getId(), "owner").andExpect(status().isOk())
                .andExpect(content().json("""
                        {"projectID": %d, "unit": "STORY_POINTS", "sprints": []}
                        """.formatted(project.getId()), true));
    }

    @Test
    void missingProjectReturns404() throws Exception {
        compare(-1, "member").andExpect(status().isNotFound());
    }

    @Test
    void nonMemberReturns403AndAnonymousRequestReturns401() throws Exception {
        compare(project.getId(), "outsider").andExpect(status().isForbidden());
        mvc.perform(get(URL, project.getId())).andExpect(status().isUnauthorized());
    }

    @Test
    void numberOfSqlStatementsDoesNotDependOnTheNumberOfSprints() throws Exception {
        Project small = projectWithCompletedSprints("One sprint", 1);
        Project large = projectWithCompletedSprints("Five sprints", 5);

        long forOneSprint = countStatements(small, 1);
        long forFiveSprints = countStatements(large, 5);

        assertEquals(forOneSprint, forFiveSprints);
    }

    @Test
    void activeDateFilterKeepsTheThreeStatementBudgetAndSkipsEventsOfRejectedSprints() throws Exception {
        // Five sprints of two days each from 2026-11-28, three events per sprint (15 events in total).
        Project measured = projectWithCompletedSprints("Filtered", 5);
        compare(measured.getId(), "owner", "from", "2026-12-01", "to", "2026-12-03")
                .andExpect(jsonPath("$.sprints.length()").value(2));

        long unfiltered = countStatements(measured, 5);
        // Keeps only the sprints of 30 Nov - 1 Dec and 2 - 3 Dec.
        long filtered = countStatements(measured, 5, "from", "2026-12-01", "to", "2026-12-03");
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();

        assertEquals(3, filtered);
        assertEquals(unfiltered, filtered);
        assertEquals(6, statistics.getEntityStatistics(SprintIssueEvent.class.getName()).getLoadCount(),
                "only the events of the two matching sprints are loaded");
    }

    private long countStatements(Project measured, int sprintCount, String... params) throws Exception {
        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        System.out.println(">>> SQL-START sprints=" + sprintCount);
        compare(measured.getId(), "owner", params).andExpect(status().isOk());
        long count = statistics.getPrepareStatementCount();
        System.out.println(">>> SQL-END sprints=" + sprintCount + " statements=" + count
                + " queries=" + statistics.getQueryExecutionCount()
                + " entityLoads=" + statistics.getEntityLoadCount()
                + " collectionLoads=" + statistics.getCollectionLoadCount());
        return count;
    }

    private Project projectWithCompletedSprints(String name, int count) {
        Project measured = saveProject(name, "owner", "member");
        for (int i = 0; i < count; i++) {
            Sprint sprint = saveSprint(measured, "Sprint " + i, false, true, at(2 * i), at(2 * i + 1));
            record(sprint, 100 + 2 * i, COMMITTED, 3, at(2 * i));
            record(sprint, 101 + 2 * i, COMMITTED, 5, at(2 * i));
            record(sprint, 100 + 2 * i, COMPLETED, 3, at(2 * i));
        }
        return measured;
    }

    private Project saveProject(String name, String owner, String member) {
        return projects.save(Project.builder().name(name).projectOwner(owner).userIDs(Set.of(member)).build());
    }

    private Sprint saveSprint(Project owner, String name, boolean active, boolean completed,
                              Instant startedAt, Instant endedAt) {
        return sprints.save(Sprint.builder().project(owner).name(name).active(active).isDone(completed)
                .startDate(START.minusSeconds(600).atZone(ZoneOffset.UTC))
                .startedAt(startedAt).endedAt(endedAt).build());
    }

    private void record(Sprint sprint, int issueID, SprintIssueEventType type, Integer estimation, Instant time) {
        events.save(SprintIssueEvent.builder().sprintID(sprint.getId()).issueID(issueID)
                .type(type).estimation(estimation).occurredAt(time).build());
    }

    private static Instant at(long days) {
        return START.plusSeconds(days * DAY);
    }

    /** @param params alternating query parameter names and values */
    private ResultActions compare(int projectID, String username, String... params) throws Exception {
        return perform(URL, projectID, username, params);
    }

    private ResultActions compareExport(int projectID, String username, String... params) throws Exception {
        return perform(EXPORT_URL, projectID, username, params);
    }

    private ResultActions perform(String url, int projectID, String username, String... params) throws Exception {
        String token = "token-for-" + username;
        when(jwtDecoder.decode(token)).thenReturn(Jwt.withTokenValue(token)
                .header("alg", "RS256").subject(username).claim("preferred_username", username).build());
        MockHttpServletRequestBuilder request = get(url, projectID).header(AUTHORIZATION, "Bearer " + token);
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        return mvc.perform(request);
    }
}
