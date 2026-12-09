package io.github.student.agile.demo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.exception.handler.ApiExceptionHandler;
import io.github.student.agile.resource.service.UserService;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.stream.StreamSupport;

import static io.github.student.agile.builder.UserBuilder.createAnotherCurrentLoggedInUser;
import static java.util.stream.Collectors.toSet;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("demo")
@AutoConfigureMockMvc
@Import(ApiExceptionHandler.class)
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        classes = {TestConfiguration.class, DemoDataIntegrationTest.CurrentTimeConfiguration.class},
        properties = {
                "spring.datasource.url=jdbc:h2:mem:demo_data;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
                "spring.flyway.enabled=true",
                "spring.jpa.hibernate.ddl-auto=none",
                "spring.jpa.defer-datasource-initialization=false",
                "spring.sql.init.mode=never"
        })
class DemoDataIntegrationTest {

    private static final String ADMIN = "admin@agile.local";
    private static final String DEVELOPER = "developer@agile.local";
    private static final Path REALM_EXPORT = Path.of("infrastructure", "auth-server", "realm-export.json");
    private static final int ONLINE_SHOP_ID = 900001;
    private static final int MOBILE_APP_ID = 900002;
    private static final int FINISHED_SPRINT_ID = 900011;
    private static final int ACTIVE_SPRINT_ID = 900013;
    private static final int EMPTY_SPRINT_ID = 900014;
    private static final String REPORT_URL = "/api/sprints/{id}/report";
    private static final String SUMMARY_URL = "/api/projects/{id}/sprints/summary";
    private static final String BURNDOWN_URL = "/api/sprints/{id}/burndown";
    private static final String BURNUP_URL = "/api/sprints/{id}/burnup";
    private static final long PLACEHOLDER_TIMESTAMP_RESOLUTION_MILLIS = 1_100;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Flyway flyway;

    @MockBean
    private UserService userService;

    @BeforeEach
    void signInAsAdmin() {
        given(userService.getCurrentLoggedUser()).willReturn(createAnotherCurrentLoggedInUser(ADMIN));
    }

    @Test
    @DisplayName("given the application started with the demo profile, when the report of a finished demo sprint is requested, then it returns metrics computed from stored events")
    void shouldReturnMetricsFromStoredEventsWhenFinishedDemoSprintReportIsRequested() throws Exception {
        var response = mvc.perform(get(REPORT_URL, FINISHED_SPRINT_ID));

        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.initialIssues", is(6)))
                .andExpect(jsonPath("$.completedIssues", is(5)))
                .andExpect(jsonPath("$.uncompletedIssues", is(1)))
                .andExpect(jsonPath("$.totalStoryPoints", is(21)))
                .andExpect(jsonPath("$.velocity", is(19)))
                .andExpect(jsonPath("$.uncompletedStoryPoints", is(2)));
    }

    @Test
    @DisplayName("given the demo data, when the sprint summary of the online shop is requested, then every sprint has consistent metrics")
    void shouldReturnSummaryOfEveryDemoSprintWhenProjectSummaryIsRequested() throws Exception {
        var response = mvc.perform(get(SUMMARY_URL, ONLINE_SHOP_ID));

        response.andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", contains("Sprint 1", "Sprint 2", "Sprint 3", "Sprint 4")))
                .andExpect(jsonPath("$[*].completedIssues", contains(5, 4, 2, 0)))
                .andExpect(jsonPath("$[*].uncompletedIssues", contains(1, 1, 4, 0)))
                .andExpect(jsonPath("$[*].velocity", contains(19, 10, 7, 0)));
    }

    @Test
    @DisplayName("given the demo data, when the burndown of the active sprint is requested, then the chart ends today with the remaining scope")
    void shouldEndBurndownTodayWhenActiveDemoSprintChartIsRequested() throws Exception {
        String today = LocalDate.now(ZoneOffset.UTC).toString();

        var response = mvc.perform(get(BURNDOWN_URL, ACTIVE_SPRINT_ID));

        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.historyAvailable", is(true)))
                .andExpect(jsonPath("$.points", hasSize(7)))
                .andExpect(jsonPath("$.points[0].remaining", is(21)))
                .andExpect(jsonPath("$.points[-1].date", is(today)))
                .andExpect(jsonPath("$.points[-1].remaining", is(16)));
    }

    @Test
    @DisplayName("given the demo data, when the burnup of the active sprint is requested, then it matches the active sprint report")
    void shouldMatchActiveSprintReportWhenActiveDemoSprintBurnupIsRequested() throws Exception {
        var burnup = mvc.perform(get(BURNUP_URL, ACTIVE_SPRINT_ID));
        var report = mvc.perform(get(REPORT_URL, ACTIVE_SPRINT_ID));

        burnup.andExpect(status().isOk())
                .andExpect(jsonPath("$.points[-1].completed", is(7)))
                .andExpect(jsonPath("$.points[-1].totalScope", is(23)));
        report.andExpect(status().isOk())
                .andExpect(jsonPath("$.velocity", is(7)))
                .andExpect(jsonPath("$.totalStoryPoints", is(23)));
    }

    @Test
    @DisplayName("given the demo data, when the empty sprint is inspected, then it has no metrics and no chart history")
    void shouldContainEmptySprintWhenDemoDataIsInspected() throws Exception {
        var report = mvc.perform(get(REPORT_URL, EMPTY_SPRINT_ID));
        var burndown = mvc.perform(get(BURNDOWN_URL, EMPTY_SPRINT_ID));

        report.andExpect(status().isOk())
                .andExpect(jsonPath("$.completedIssues", is(0)))
                .andExpect(jsonPath("$.uncompletedIssues", is(0)))
                .andExpect(jsonPath("$.totalStoryPoints", is(0)));
        burndown.andExpect(status().isOk())
                .andExpect(jsonPath("$.historyAvailable", is(false)))
                .andExpect(jsonPath("$.points", empty()));
    }

    @Test
    @DisplayName("given the demo data, when issues are inspected, then some sprint issues have no estimation")
    void shouldContainIssuesWithoutEstimationWhenDemoDataIsInspected() {
        Integer unestimatedSprintIssues = jdbcTemplate.queryForObject(
                "select count(*) from sprint_issue_event where id >= 900000 and estimation is null", Integer.class);

        assertThat(unestimatedSprintIssues).isPositive();
    }

    @Test
    @DisplayName("given the demo data, when the event log is inspected, then the scope of a finished and of the active sprint changed during the sprint")
    void shouldContainScopeChangeDuringSprintWhenDemoDataIsInspected() {
        List<Integer> sprintsWithScopeChange = jdbcTemplate.queryForList("""
                select sprint_id from sprint_issue_event
                where type in ('ADDED', 'REMOVED') and id >= 900000
                group by sprint_id
                having count(distinct type) = 2
                order by sprint_id
                """, Integer.class);

        assertThat(sprintsWithScopeChange).containsExactly(FINISHED_SPRINT_ID, ACTIVE_SPRINT_ID);
    }

    @Test
    @DisplayName("given the demo data already loaded, when the application starts again, then the demo migration runs again and leaves the same data")
    void shouldReloadSameDataWhenDemoMigrationRunsAgain() throws InterruptedException {
        List<Integer> countsBefore = demoRowCounts();
        Thread.sleep(PLACEHOLDER_TIMESTAMP_RESOLUTION_MILLIS);

        MigrateResult result = flyway.migrate();

        assertThat(result.migrationsExecuted).isEqualTo(1);
        assertThat(demoRowCounts()).isEqualTo(countsBefore).containsExactly(2, 3, 6, 23, 43);
    }

    @Test
    @DisplayName("given the demo data, when project members are inspected, then every member is a user of the imported Keycloak realm")
    void shouldAssignOnlyRealmUsersWhenDemoDataIsInspected() throws IOException {
        Set<String> realmUsers = realmUsernames();

        List<String> members = jdbcTemplate.queryForList(
                "select userids from users where project_id in (900001, 900002)", String.class);

        assertThat(realmUsers).containsAll(members);
    }

    @Test
    @DisplayName("given the demo data, when project members are inspected, then the developer belongs only to the online shop")
    void shouldGiveMobileAppOnlyToAdminWhenDemoDataIsInspected() {
        List<String> onlineShopMembers = membersOf(ONLINE_SHOP_ID);
        List<String> mobileAppMembers = membersOf(MOBILE_APP_ID);

        assertThat(onlineShopMembers).containsExactlyInAnyOrder(ADMIN, DEVELOPER);
        assertThat(mobileAppMembers).containsExactly(ADMIN);
    }

    private List<String> membersOf(int projectId) {
        return jdbcTemplate.queryForList("select userids from users where project_id = ?", String.class, projectId);
    }

    private List<Integer> demoRowCounts() {
        return List.of(
                count("select count(*) from project where projectid in (900001, 900002)"),
                count("select count(*) from users where project_id in (900001, 900002)"),
                count("select count(*) from sprint where projectid in (900001, 900002)"),
                count("select count(*) from issue where projectid in (900001, 900002)"),
                count("select count(*) from sprint_issue_event where id >= 900000"));
    }

    private Integer count(String sql) {
        return jdbcTemplate.queryForObject(sql, Integer.class);
    }

    private static Set<String> realmUsernames() throws IOException {
        JsonNode users = new ObjectMapper().readTree(REALM_EXPORT.toFile()).path("users");
        return StreamSupport.stream(users.spliterator(), false)
                .map(user -> user.path("username").asText())
                .collect(toSet());
    }

    static class CurrentTimeConfiguration {

        @Bean
        public Clock clock() {
            return Clock.systemUTC();
        }
    }
}
