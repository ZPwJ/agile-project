package io.github.student.agile.analytics;

import io.github.student.agile.common.exception.ResourceNotFoundException;
import io.github.student.agile.issue.EstimationUnit;
import io.github.student.agile.security.JwtAuthConverter;
import io.github.student.agile.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static io.github.student.agile.common.exception.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(value = SprintAnalyticsRestController.class, properties = "jwt.auth.converter.resource-id=agile-project-server")
@Import({SecurityConfig.class, JwtAuthConverter.class})
class SprintAnalyticsRestControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private SprintAnalyticsService service;
    @MockBean
    private JwtDecoder jwtDecoder;

    @Test
    void reportTest() throws Exception {
        when(service.getSprintReport(7)).thenReturn(SprintReportDTO.builder().id(7).velocity(5).unit(EstimationUnit.HOURS).build());

        mockMvc.perform(get("/api/analytics/sprints/7/report").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.velocity").value(5))
                .andExpect(jsonPath("$.unit").value("HOURS"));
    }

    @Test
    void report_unknownSprintIsNotFoundTest() throws Exception {
        when(service.getSprintReport(7)).thenThrow(new ResourceNotFoundException(SPRINT_DOES_NOT_EXISTS));

        mockMvc.perform(get("/api/analytics/sprints/7/report").with(jwt())).andExpect(status().isNotFound());
    }

    @Test
    void burndownAndBurnupTest() throws Exception {
        when(service.getSprintBurndown(7)).thenReturn(BurndownDTO.builder().unit("STORY_POINTS")
                .points(List.of(BurndownPointDTO.builder().date(LocalDate.of(2026, 12, 1)).remaining(8).build())).build());
        when(service.getSprintBurnup(7)).thenReturn(BurnupDTO.builder().unit("STORY_POINTS").points(List.of()).build());

        mockMvc.perform(get("/api/analytics/sprints/7/burndown").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.points[0].date").value("2026-12-01"))
                .andExpect(jsonPath("$.points[0].remaining").value(8));
        mockMvc.perform(get("/api/analytics/sprints/7/burnup").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unit").value("STORY_POINTS"));
    }

    @Test
    void comparison_parsesDateFilterTest() throws Exception {
        when(service.compareProjectSprints(3, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(SprintComparisonDTO.builder().projectId(3).sprintCount(0).sprints(List.of()).build());

        mockMvc.perform(get("/api/analytics/projects/3/sprint-comparison").param("from", "2026-12-01").param("to", "2026-12-31").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(3));
    }

    @Test
    void comparison_invalidDateIsBadRequestTest() throws Exception {
        mockMvc.perform(get("/api/analytics/projects/3/sprint-comparison").param("from", "01.12.2026").with(jwt()))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void reportCsvExportTest() throws Exception {
        when(service.exportSprintReportCsv(7)).thenReturn("header\nrow\n");

        mockMvc.perform(get("/api/analytics/sprints/7/report/export").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("text/csv")))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"sprint-7-report.csv\""))
                .andExpect(content().string("header\nrow\n"));
    }

    @Test
    void comparisonCsvExportTest() throws Exception {
        when(service.exportProjectSprintsComparisonCsv(3, null, null)).thenReturn("header\n");

        mockMvc.perform(get("/api/analytics/projects/3/sprint-comparison/export").param("format", "CSV").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"project-3-sprint-comparison.csv\""));
        verify(service).exportProjectSprintsComparisonCsv(3, null, null);
    }

    @Test
    void unsupportedExportFormatIsBadRequestTest() throws Exception {
        mockMvc.perform(get("/api/analytics/sprints/7/report/export").param("format", "xlsx").with(jwt()))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void requestWithoutTokenIsUnauthorizedTest() throws Exception {
        mockMvc.perform(get("/api/analytics/sprints/7/report")).andExpect(status().isUnauthorized());
    }
}
