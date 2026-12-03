package io.github.student.agile.analytics;

import io.github.student.agile.analytics.dto.BurndownDTO;
import io.github.student.agile.analytics.dto.BurndownPointDTO;
import io.github.student.agile.analytics.dto.BurnupDTO;
import io.github.student.agile.analytics.dto.BurnupPointDTO;
import io.github.student.agile.analytics.dto.EstimationUnit;
import io.github.student.agile.analytics.dto.SprintComparisonDTO;
import io.github.student.agile.analytics.dto.SprintReportDTO;
import io.github.student.agile.analytics.dto.SprintState;
import io.github.student.agile.analytics.service.SprintChartService;
import io.github.student.agile.analytics.service.SprintComparisonCsvService;
import io.github.student.agile.analytics.service.SprintComparisonService;
import io.github.student.agile.analytics.service.SprintReportService;
import io.github.student.agile.config.TestConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(classes = {TestConfiguration.class})
class AnalyticsApiContractTest {

    private static final Instant START = Instant.parse("2026-03-02T09:00:00Z");
    private static final String COMPARISON_URL = "/api/scrum-project/3/sprint-comparison";

    @Autowired
    private MockMvc mvc;

    @MockBean
    private SprintReportService sprintReportService;

    @MockBean
    private SprintChartService sprintChartService;

    @MockBean
    private SprintComparisonService sprintComparisonService;

    @MockBean
    private SprintComparisonCsvService sprintComparisonCsvService;

    @Test
    void report_isSerializedAccordingToContract() throws Exception {

        when(sprintReportService.getReport(12)).thenReturn(SprintReportDTO.builder()
                .sprintId(12)
                .state(SprintState.ACTIVE)
                .startDate(START)
                .unit(EstimationUnit.STORY_POINTS)
                .velocity(5)
                .build());

        mvc.perform(get("/api/sprint/12/report"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId").value(12))
                .andExpect(jsonPath("$.state").value("ACTIVE"))
                .andExpect(jsonPath("$.startDate").value("2026-03-02T09:00:00Z"))
                .andExpect(jsonPath("$.unit").value("STORY_POINTS"))
                .andExpect(jsonPath("$.historyAvailable").value(false))
                .andExpect(jsonPath("$.velocity").value(5))
                .andExpect(content().string(containsString("\"endDate\":null")))
                .andExpect(content().string(containsString("\"initialIssueCount\":null")));
    }

    @Test
    void burndown_returnsPoints() throws Exception {

        when(sprintChartService.getBurndown(12)).thenReturn(BurndownDTO.builder()
                .sprintId(12)
                .points(List.of(new BurndownPointDTO(START, 8)))
                .build());

        mvc.perform(get("/api/sprint/12/burndown"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.points[0].timestamp").value("2026-03-02T09:00:00Z"))
                .andExpect(jsonPath("$.points[0].remaining").value(8));
    }

    @Test
    void burnup_returnsPoints() throws Exception {

        when(sprintChartService.getBurnup(12)).thenReturn(BurnupDTO.builder()
                .sprintId(12)
                .points(List.of(new BurnupPointDTO(START, 0, 8)))
                .build());

        mvc.perform(get("/api/sprint/12/burnup"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.points[0].completed").value(0))
                .andExpect(jsonPath("$.points[0].totalScope").value(8));
    }

    @Test
    void comparison_passesDateFilterAndReturnsEmptyList() throws Exception {

        LocalDate from = LocalDate.of(2026, 3, 1);
        LocalDate to = LocalDate.of(2026, 3, 31);
        when(sprintComparisonService.compare(3, from, to)).thenReturn(SprintComparisonDTO.builder()
                .projectId(3)
                .from(from)
                .to(to)
                .build());

        mvc.perform(get(COMPARISON_URL).param("from", "2026-03-01").param("to", "2026-03-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-03-01"))
                .andExpect(jsonPath("$.to").value("2026-03-31"))
                .andExpect(jsonPath("$.sprints").isEmpty());
    }

    @Test
    void comparison_withoutFilterPassesNulls() throws Exception {

        when(sprintComparisonService.compare(3, null, null))
                .thenReturn(SprintComparisonDTO.builder().projectId(3).build());

        mvc.perform(get(COMPARISON_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value(nullValue()));

        verify(sprintComparisonService).compare(3, null, null);
    }

    @Test
    void comparison_rejectsInvalidDateFormat() throws Exception {

        mvc.perform(get(COMPARISON_URL).param("from", "01.03.2026"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(sprintComparisonService);
    }

    @Test
    void csvExport_setsContentTypeAndFileName() throws Exception {

        String csv = "projectId,sprintId,sprintName\r\n3,12,Zażółć\r\n";
        when(sprintComparisonCsvService.export(3, LocalDate.of(2026, 3, 1), null)).thenReturn(csv);

        mvc.perform(get(COMPARISON_URL + "/csv").param("from", "2026-03-01"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"sprint-comparison-project-3.csv\""))
                .andExpect(content().bytes(csv.getBytes(StandardCharsets.UTF_8)));
    }
}
