package io.github.student.agile.integration;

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
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;

import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMMITTED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMPLETED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.REMOVED;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@EnableAutoConfiguration
@AutoConfigureMockMvc
@SpringBootTest(classes = {TestConfiguration.class, SecurityConfig.class, JwtAuthConverter.class},
        properties = "jwt.auth.converter.resource-id=agile-project-server")
class SprintReportRestControllerIntegrationTest {

    private static final String URL = "/api/report/sprint/{sprintID}";
    private static final String BURNDOWN_URL = URL + "/burndown";
    private static final String BURNUP_URL = URL + "/burnup";
    private static final Instant START = Instant.parse("2026-11-28T10:00:00Z");
    private static final Instant END = START.plusSeconds(60);

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ProjectRepository projects;
    @Autowired
    private SprintRepository sprints;
    @Autowired
    private SprintIssueEventRepository events;
    @Autowired
    private JdbcTemplate jdbc;
    @MockBean
    private JwtDecoder jwtDecoder;

    private Project project;

    @BeforeEach
    void setUp() {
        project = projects.save(Project.builder().name("G3").projectOwner("owner").userIDs(Set.of("member")).build());
    }

    @Test
    void defaultTestDatabaseDoesNotContainDemoData() {
        assertEquals(0, jdbc.queryForObject("""
                select (select count(*) from project where projectid = -110)
                     + (select count(*) from sprint where projectid = -110)
                     + (select count(*) from issue where projectid = -110)
                     + (select count(*) from sprint_issue_event where sprintid between -1103 and -1101)
                """, Integer.class));
    }

    @Test
    void activeReportMatchesTheDtoAndUsesLongTotalsFromTheSelectedSprint() throws Exception {
        Sprint sprint = saveSprint(true, false, START, null);
        for (int issueID = 1; issueID <= 4; issueID++) {
            record(sprint, issueID, COMMITTED, Integer.MAX_VALUE, START);
        }
        record(sprint, 5, COMMITTED, null, START);
        record(sprint, 1, COMPLETED, 1, START.plusSeconds(1));
        record(sprint, 2, COMPLETED, 1, START.plusSeconds(1));
        Sprint otherSprint = saveSprint(false, true, START, END);
        record(otherSprint, 6, COMMITTED, 99, START);
        record(otherSprint, 6, COMPLETED, 99, START.plusSeconds(1));

        report(sprint.getId(), "member").andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "sprintID": %d, "sprintName": "Sprint 1", "projectID": %d,
                          "status": "ACTIVE", "startedAt": "2026-11-28T10:00:00Z", "endedAt": null,
                          "initialIssueCount": 5, "completedIssueCount": 2, "uncompletedIssueCount": 3,
                          "velocity": 4294967294, "uncompletedPoints": 4294967294,
                          "unit": "STORY_POINTS", "historyAvailable": true
                        }
                        """.formatted(sprint.getId(), project.getId()), true))
                .andExpect(jsonPath("$.velocity").value(2L * Integer.MAX_VALUE))
                .andExpect(jsonPath("$.uncompletedPoints").value(2L * Integer.MAX_VALUE));
    }

    @Test
    void completedReportUsesActualEndAndKeepsZeroForAnEmptyFinalScope() throws Exception {
        Sprint sprint = saveSprint(false, true, START, END);
        record(sprint, 1, COMMITTED, 5, START);
        record(sprint, 1, COMPLETED, 5, START.plusSeconds(1));
        record(sprint, 1, REMOVED, 5, END);
        record(sprint, 2, ADDED, 13, END.plusSeconds(1));

        report(sprint.getId(), "owner").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.endedAt").value(END.toString()))
                .andExpect(jsonPath("$.initialIssueCount").value(1))
                .andExpect(jsonPath("$.completedIssueCount").value(0))
                .andExpect(jsonPath("$.uncompletedIssueCount").value(0))
                .andExpect(jsonPath("$.velocity").value(0))
                .andExpect(jsonPath("$.uncompletedPoints").value(0));
    }

    @Test
    void activeSprintWithoutOpeningSnapshotReturnsNullMetrics() throws Exception {
        Sprint sprint = saveSprint(true, false, null, null);
        record(sprint, 1, ADDED, 5, START);

        report(sprint.getId(), "member").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.startedAt").value(nullValue()))
                .andExpect(jsonPath("$.historyAvailable").value(false))
                .andExpect(jsonPath("$.initialIssueCount").value(nullValue()))
                .andExpect(jsonPath("$.completedIssueCount").value(nullValue()))
                .andExpect(jsonPath("$.uncompletedIssueCount").value(nullValue()))
                .andExpect(jsonPath("$.velocity").value(nullValue()))
                .andExpect(jsonPath("$.uncompletedPoints").value(nullValue()));
    }

    @Test
    void missingSprintReturns404() throws Exception {
        report(-1, "member").andExpect(status().isNotFound());
    }

    @Test
    void unstartedSprintReturns409EvenWithAPlannedStart() throws Exception {
        report(saveSprint(false, false, null, null).getId(), "member").andExpect(status().isConflict());
    }

    @Test
    void memberOfAnotherProjectReturns403AndAnonymousRequestReturns401() throws Exception {
        Sprint sprint = saveSprint(true, false, START, null);
        project = projects.save(Project.builder().name("Other project").projectOwner("other-owner")
                .userIDs(Set.of("outsider")).build());
        Sprint otherSprint = saveSprint(true, false, START, null);

        report(otherSprint.getId(), "outsider").andExpect(status().isOk());
        report(sprint.getId(), "outsider").andExpect(status().isForbidden());
        mvc.perform(get(URL, sprint.getId())).andExpect(status().isUnauthorized());
    }

    @Test
    void burndownUsesPersistedHistoryAndActualEnd() throws Exception {
        Sprint sprint = saveSprint(false, true, START, END);
        record(sprint, 1, COMMITTED, Integer.MAX_VALUE, START);
        record(sprint, 2, COMMITTED, Integer.MAX_VALUE, START);
        record(sprint, 1, COMPLETED, 1, END);
        record(sprint, 3, ADDED, 13, END.plusSeconds(1));
        Sprint other = saveSprint(false, true, START, END);
        record(other, 9, COMMITTED, 99, START);

        request(BURNDOWN_URL, sprint.getId(), "member").andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "sprintID": %d, "unit": "STORY_POINTS", "historyAvailable": true,
                          "points": [
                            {"timestamp": "%s", "remainingPoints": 4294967294},
                            {"timestamp": "%s", "remainingPoints": 2147483647}
                          ]
                        }
                        """.formatted(sprint.getId(), START, END), true));
    }

    @Test
    void chartsWithoutCommitmentsHaveNoPoints() throws Exception {
        Sprint sprint = saveSprint(false, true, START, END);
        record(sprint, 1, ADDED, 5, END);

        request(BURNDOWN_URL, sprint.getId(), "owner").andExpect(status().isOk())
                .andExpect(jsonPath("$.historyAvailable").value(false))
                .andExpect(jsonPath("$.points").isEmpty());
        request(BURNUP_URL, sprint.getId(), "owner").andExpect(status().isOk())
                .andExpect(jsonPath("$.historyAvailable").value(false))
                .andExpect(jsonPath("$.points").isEmpty());
    }

    @Test
    void incompleteJournalPreservesTheReportFlagButCannotProduceChartPoints() throws Exception {
        Sprint sprint = saveSprint(false, true, START, END);
        record(sprint, 1, COMMITTED, 5, START);
        record(sprint, 2, COMPLETED, 3, END);

        report(sprint.getId(), "member").andExpect(status().isOk())
                .andExpect(jsonPath("$.historyAvailable").value(true))
                .andExpect(jsonPath("$.initialIssueCount").value(1))
                .andExpect(jsonPath("$.uncompletedPoints").value(nullValue()));
        request(BURNDOWN_URL, sprint.getId(), "member").andExpect(status().isOk())
                .andExpect(jsonPath("$.historyAvailable").value(false))
                .andExpect(jsonPath("$.points").isEmpty());
        request(BURNUP_URL, sprint.getId(), "member").andExpect(status().isOk())
                .andExpect(jsonPath("$.historyAvailable").value(false))
                .andExpect(jsonPath("$.points").isEmpty());
    }

    @Test
    void missingBurndownReturns404() throws Exception {
        request(BURNDOWN_URL, -1, "member").andExpect(status().isNotFound());
    }

    @Test
    void burndownUsesReportAuthorizationAndLifecycleErrors() throws Exception {
        Sprint sprint = saveSprint(false, false, null, null);

        request(BURNDOWN_URL, sprint.getId(), "owner").andExpect(status().isConflict());
        request(BURNDOWN_URL, sprint.getId(), "outsider").andExpect(status().isForbidden());
        mvc.perform(get(BURNDOWN_URL, sprint.getId())).andExpect(status().isUnauthorized());
    }

    @Test
    void burnupUsesLongTotalsOnlyFromTheSelectedSprintThroughActualEnd() throws Exception {
        Sprint sprint = saveSprint(false, true, START, END);
        record(sprint, 1, COMMITTED, Integer.MAX_VALUE, START);
        record(sprint, 2, ADDED, Integer.MAX_VALUE, START.plusSeconds(1));
        record(sprint, 1, COMPLETED, 1, START.plusSeconds(2));
        record(sprint, 2, COMPLETED, 1, END);
        record(sprint, 1, REMOVED, 1, END.plusSeconds(1));
        Sprint other = saveSprint(false, true, START, END);
        record(other, 3, COMMITTED, 99, START);
        record(other, 3, COMPLETED, 99, END);

        request(BURNUP_URL, sprint.getId(), "member").andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "sprintID": %d, "unit": "STORY_POINTS", "historyAvailable": true,
                          "points": [
                            {"timestamp": "%s", "completedPoints": 0, "scopePoints": 2147483647},
                            {"timestamp": "%s", "completedPoints": 4294967294, "scopePoints": 4294967294}
                          ]
                        }
                        """.formatted(sprint.getId(), START, END), true));
    }

    @Test
    void burnupSerializesMultiDayPointsAtUtcBoundaries() throws Exception {
        Instant firstMidnight = Instant.parse("2026-11-29T00:00:00Z");
        Instant secondMidnight = Instant.parse("2026-11-30T00:00:00Z");
        Instant end = Instant.parse("2026-11-30T10:00:00Z");
        Sprint sprint = saveSprint(false, true, START, end);
        record(sprint, 1, COMMITTED, 5, START);
        record(sprint, 2, ADDED, 3, firstMidnight.minusNanos(1_000));
        record(sprint, 1, COMPLETED, 5, firstMidnight);
        record(sprint, 1, REMOVED, 5, secondMidnight);
        record(sprint, 2, COMPLETED, 3, end);

        request(BURNUP_URL, sprint.getId(), "member").andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("""
                        {
                          "sprintID": %d, "unit": "STORY_POINTS", "historyAvailable": true,
                          "points": [
                            {"timestamp": "2026-11-28T10:00:00Z", "completedPoints": 0, "scopePoints": 5},
                            {"timestamp": "2026-11-28T23:59:59.999999999Z", "completedPoints": 0, "scopePoints": 8},
                            {"timestamp": "2026-11-29T23:59:59.999999999Z", "completedPoints": 5, "scopePoints": 8},
                            {"timestamp": "2026-11-30T10:00:00Z", "completedPoints": 3, "scopePoints": 3}
                          ]
                        }
                        """.formatted(sprint.getId()), true));
    }

    @Test
    void burnupUsesReportAuthorizationAndLifecycleErrors() throws Exception {
        Sprint sprint = saveSprint(false, false, null, null);

        request(BURNUP_URL, -1, "member").andExpect(status().isNotFound());
        request(BURNUP_URL, sprint.getId(), "owner").andExpect(status().isConflict());
        request(BURNUP_URL, sprint.getId(), "outsider").andExpect(status().isForbidden());
        mvc.perform(get(BURNUP_URL, sprint.getId())).andExpect(status().isUnauthorized());
    }

    private Sprint saveSprint(boolean active, boolean completed, Instant startedAt, Instant endedAt) {
        return sprints.save(Sprint.builder().project(project).name("Sprint 1").active(active).isDone(completed)
                .startDate(START.minusSeconds(600).atZone(ZoneOffset.UTC))
                .startedAt(startedAt).endedAt(endedAt).build());
    }

    private void record(Sprint sprint, int issueID, SprintIssueEventType type, Integer estimation, Instant time) {
        events.save(SprintIssueEvent.builder().sprintID(sprint.getId()).issueID(issueID)
                .type(type).estimation(estimation).occurredAt(time).build());
    }

    private ResultActions report(int sprintID, String username) throws Exception {
        return request(URL, sprintID, username);
    }

    private ResultActions request(String url, int sprintID, String username) throws Exception {
        String token = "token-for-" + username;
        when(jwtDecoder.decode(token)).thenReturn(Jwt.withTokenValue(token)
                .header("alg", "RS256").subject(username).claim("preferred_username", username).build());
        return mvc.perform(get(url, sprintID).header(AUTHORIZATION, "Bearer " + token));
    }
}
