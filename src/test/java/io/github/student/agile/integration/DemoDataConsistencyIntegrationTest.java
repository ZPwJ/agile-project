package io.github.student.agile.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.TextNode;
import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.service.UserService;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Consistency of the analytics endpoints on the demo data ({@code data-demo.sql}, profile "demo"):
 * the sprint report, burndown, burnup, project sprint comparison and its CSV export must give the same numbers,
 * and the report must give the expected values described in docs/sprint-analytics.md, section "Demo data".
 *
 * <p>The script is the same file the "demo" profile loads; it is run inside the test transaction and rolled back.
 * Responses are read with the application's {@link ObjectMapper}, as a client would see them.</p>
 */
@Transactional
@EnableJpaAuditing
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = {TestConfiguration.class})
@Sql(scripts = "classpath:data-demo.sql")
class DemoDataConsistencyIntegrationTest {

    private static final int PROJECT_ID = 9001;
    private static final int SPRINT_1 = 9001;
    private static final int SPRINT_2 = 9002;
    private static final String UTF8_BOM = "\uFEFF";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockBean
    private UserService userService;

    // --- expected values (docs/sprint-analytics.md, "Demo data") ---

    @Test
    void sprint1Report_hasExpectedValues() throws Exception {
        // A (3), B (5 -> 8), C (no estimation), D (2) at start; E (3) added; D removed; A, E, B completed
        JsonNode report = report(SPRINT_1);

        assertTrue(report.get("historyAvailable").asBoolean());
        assertEquals(4, report.get("initialIssueCount").asInt());
        assertEquals(3, report.get("completedIssueCount").asInt());
        assertEquals(1, report.get("uncompletedIssueCount").asInt());
        assertEquals(14, report.get("velocity").asInt());
        assertEquals(0, report.get("uncompletedEstimation").asInt());
    }

    @Test
    void sprint2Report_hasExpectedValues() throws Exception {
        // C (no estimation), F (5), G (8) at start; F completed
        JsonNode report = report(SPRINT_2);

        assertTrue(report.get("historyAvailable").asBoolean());
        assertEquals(3, report.get("initialIssueCount").asInt());
        assertEquals(1, report.get("completedIssueCount").asInt());
        assertEquals(2, report.get("uncompletedIssueCount").asInt());
        assertEquals(5, report.get("velocity").asInt());
        assertEquals(8, report.get("uncompletedEstimation").asInt());
    }

    @Test
    void sprint1Burnup_showsTheScopeChange() throws Exception {
        JsonNode points = chart(SPRINT_1, "burnup").get("points");

        // 3 + 5 + 0 + 2 at start; +3 (E added), +3 (B re-estimated 5 -> 8), -2 (D removed)
        assertEquals(10, points.get(0).get("totalScope").asInt());
        assertEquals(14, last(points).get("totalScope").asInt());
    }

    // --- consistency between the endpoints ---

    @ParameterizedTest
    @ValueSource(ints = {SPRINT_1, SPRINT_2})
    void chartsEndAtTheReportValues(int sprintId) throws Exception {
        JsonNode report = report(sprintId);
        JsonNode burnup = chart(sprintId, "burnup");
        JsonNode burndown = chart(sprintId, "burndown");

        assertTrue(burnup.get("historyAvailable").asBoolean());
        assertTrue(burndown.get("historyAvailable").asBoolean());
        assertEquals(report.get("velocity").asInt(), last(burnup.get("points")).get("completedWork").asInt(),
                "last burnup completedWork = velocity");
        assertEquals(report.get("uncompletedEstimation").asInt(), last(burndown.get("points")).get("remainingWork").asInt(),
                "last burndown remainingWork = uncompleted estimation");
        assertEquals(report.get("velocity").asInt() + report.get("uncompletedEstimation").asInt(),
                last(burnup.get("points")).get("totalScope").asInt(),
                "last burnup totalScope = velocity + uncompleted estimation");
    }

    @ParameterizedTest
    @ValueSource(ints = {SPRINT_1, SPRINT_2})
    void burndownAndBurnupDescribeTheSamePoints(int sprintId) throws Exception {
        JsonNode report = report(sprintId);
        JsonNode burnup = chart(sprintId, "burnup").get("points");
        JsonNode burndown = chart(sprintId, "burndown").get("points");

        assertEquals(burnup.size(), burndown.size());
        for (int i = 0; i < burnup.size(); i++) {
            assertEquals(burnup.get(i).get("timestamp").asText(), burndown.get(i).get("timestamp").asText());
            assertEquals(burnup.get(i).get("totalScope").asInt() - burnup.get(i).get("completedWork").asInt(),
                    burndown.get(i).get("remainingWork").asInt(), "remainingWork = totalScope - completedWork at point " + i);
        }
        // the charts cover the whole sprint: from its start to its end
        assertSameMoment(report.get("startDate"), burnup.get(0).get("timestamp"));
        assertSameMoment(report.get("endDate"), last(burnup).get("timestamp"));
    }

    @Test
    void comparisonRowsMatchTheReports() throws Exception {
        JsonNode rows = comparison();

        assertEquals(2, rows.size());
        int[] sprintIds = {SPRINT_1, SPRINT_2};
        for (int i = 0; i < sprintIds.length; i++) {
            JsonNode row = rows.get(i);
            JsonNode report = report(sprintIds[i]);
            assertEquals(sprintIds[i], row.get("sprintId").asInt(), "oldest sprint first");
            assertEquals(report.get("sprintName").asText(), row.get("sprintName").asText());
            assertEquals(report.get("completedIssueCount").asInt(), row.get("completedIssueCount").asInt());
            assertEquals(report.get("uncompletedIssueCount").asInt(), row.get("uncompletedIssueCount").asInt());
            assertEquals(report.get("velocity").asInt(), row.get("velocity").asInt());
            assertSameMoment(report.get("startDate"), row.get("startDate"));
            assertSameMoment(report.get("endDate"), row.get("endDate"));
        }
    }

    @Test
    void csvRowsMatchTheComparison() throws Exception {
        JsonNode rows = comparison();
        List<String[]> csv = csvLines(exportCsv());

        assertEquals(rows.size() + 1, csv.size(), "header and one line per sprint");
        List<String> header = List.of(csv.get(0));
        for (int i = 0; i < rows.size(); i++) {
            String[] line = csv.get(i + 1);
            JsonNode row = rows.get(i);
            assertEquals(row.get("sprintId").asText(), line[header.indexOf("sprintId")]);
            assertEquals(row.get("sprintName").asText(), line[header.indexOf("sprintName")]);
            assertEquals(row.get("completedIssueCount").asText(), line[header.indexOf("completedIssueCount")]);
            assertEquals(row.get("uncompletedIssueCount").asText(), line[header.indexOf("uncompletedIssueCount")]);
            assertEquals(row.get("velocity").asText(), line[header.indexOf("velocity")]);
            assertSameMoment(row.get("startDate"), TextNode.valueOf(line[header.indexOf("startDate")]));
            assertSameMoment(row.get("endDate"), TextNode.valueOf(line[header.indexOf("endDate")]));
        }
    }

    // --- the script itself ---

    /** The "demo" profile runs the script on every start, so a restart must not add rows or fail. */
    @Test
    void demoScriptCanRunAgainWithoutDuplicates() {
        List<Integer> before = demoRowCounts();

        // the connection of the test transaction, so the second run is rolled back as well
        Connection connection = DataSourceUtils.getConnection(dataSource);
        ScriptUtils.executeSqlScript(connection, new ClassPathResource("data-demo.sql"));

        assertEquals(List.of(1, 1, 2, 7, 7, 14), before, "project, backlog, sprints, issues, backlog entries, events");
        assertEquals(before, demoRowCounts());
    }

    private List<Integer> demoRowCounts() {
        return List.of(
                count("select count(*) from project where projectid = 9001"),
                count("select count(*) from backlog where backlogid = 9001"),
                count("select count(*) from sprint where projectid = 9001"),
                count("select count(*) from issue where projectid = 9001"),
                count("select count(*) from backlog_issues where backlog_backlogid = 9001"),
                count("select count(*) from sprint_issue_event where sprintid in (9001, 9002)"));
    }

    private int count(String sql) {
        return jdbcTemplate.queryForObject(sql, Integer.class);
    }

    // --- helpers ---

    private JsonNode report(int sprintId) throws Exception {
        return getJson("/api/analytics/sprints/{sprintId}/report", sprintId);
    }

    private JsonNode chart(int sprintId, String type) throws Exception {
        return getJson("/api/analytics/sprints/{sprintId}/" + type, sprintId);
    }

    private JsonNode comparison() throws Exception {
        return getJson("/api/analytics/projects/{projectId}/sprints", PROJECT_ID);
    }

    /** The file from the CSV export endpoint, without its UTF-8 byte order mark. */
    private String exportCsv() throws Exception {
        byte[] file = mvc.perform(get("/api/analytics/projects/{projectId}/sprints/export.csv", PROJECT_ID))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"sprint-comparison-project-" + PROJECT_ID + ".csv\""))
                .andReturn().getResponse().getContentAsByteArray();
        String csv = new String(file, StandardCharsets.UTF_8);
        assertTrue(csv.startsWith(UTF8_BOM), "the file starts with the UTF-8 byte order mark");
        return csv.substring(UTF8_BOM.length());
    }

    private JsonNode getJson(String url, int id) throws Exception {
        String body = mvc.perform(get(url, id))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    private static JsonNode last(JsonNode array) {
        return array.get(array.size() - 1);
    }

    private static void assertSameMoment(JsonNode expected, JsonNode actual) {
        assertTrue(ZonedDateTime.parse(expected.asText()).isEqual(ZonedDateTime.parse(actual.asText())),
                expected.asText() + " and " + actual.asText() + " are different moments");
    }

    /** The demo values contain no commas, quotes or line breaks, so a simple split is enough here. */
    private static List<String[]> csvLines(String csv) {
        List<String[]> lines = new ArrayList<>();
        for (String line : csv.split("\r\n")) {
            lines.add(line.split(",", -1));
        }
        return lines;
    }
}
