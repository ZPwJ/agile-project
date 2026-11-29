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

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;

import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMMITTED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMPLETED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@EnableAutoConfiguration
@AutoConfigureMockMvc
@SpringBootTest(classes = {TestConfiguration.class, SecurityConfig.class, JwtAuthConverter.class},
        properties = {"jwt.auth.converter.resource-id=agile-project-server",
                "spring.jpa.properties.hibernate.generate_statistics=true"})
class SprintComparisonRestControllerIntegrationTest {

    private static final String URL = "/api/report/project/{projectID}/sprints";
    private static final Instant START = Instant.parse("2026-11-28T10:00:00Z");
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

    private Project project;

    @BeforeEach
    void setUp() {
        project = saveProject("G3", "owner", "member");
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

    private long countStatements(Project measured, int sprintCount) throws Exception {
        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        System.out.println(">>> SQL-START sprints=" + sprintCount);
        compare(measured.getId(), "owner").andExpect(status().isOk());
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

    private ResultActions compare(int projectID, String username) throws Exception {
        String token = "token-for-" + username;
        when(jwtDecoder.decode(token)).thenReturn(Jwt.withTokenValue(token)
                .header("alg", "RS256").subject(username).claim("preferred_username", username).build());
        return mvc.perform(get(URL, projectID).header(AUTHORIZATION, "Bearer " + token));
    }
}
