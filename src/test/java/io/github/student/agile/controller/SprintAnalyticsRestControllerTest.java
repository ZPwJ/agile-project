package io.github.student.agile.controller;

import com.fasterxml.jackson.databind.SerializationFeature;
import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.resource.analytics.SprintReportService;
import io.github.student.agile.resource.controller.ApiExceptionHandler;
import io.github.student.agile.resource.controller.SprintAnalyticsRestController;
import io.github.student.agile.resource.dto.analytics.SprintReportDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.ZonedDateTime;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Endpoint tests of {@code GET /api/analytics/sprints/{sprintId}/report} with a standalone MockMvc
 * (the service is mocked, errors go through {@link ApiExceptionHandler}).
 */
class SprintAnalyticsRestControllerTest {

    private static final String REPORT_URL = "/api/analytics/sprints/{sprintId}/report";

    private SprintReportService reportService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        reportService = mock(SprintReportService.class);
        mvc = MockMvcBuilders.standaloneSetup(new SprintAnalyticsRestController(reportService))
                .setControllerAdvice(new ApiExceptionHandler())
                // Standalone MockMvc does not use Spring Boot's ObjectMapper; like Boot, write dates as ISO-8601 text
                .setMessageConverters(new MappingJackson2HttpMessageConverter(Jackson2ObjectMapperBuilder.json()
                        .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                        .build()))
                .build();
    }

    @Test
    void existingSprint_returns200WithReport() throws Exception {
        when(reportService.getSprintReport(7)).thenReturn(SprintReportDTO.builder()
                .sprintId(7)
                .sprintName("Sprint 7")
                .projectId(3)
                .startDate(ZonedDateTime.parse("2026-11-02T09:00:00Z"))
                .endDate(null)
                .historyAvailable(true)
                .initialIssueCount(3)
                .completedIssueCount(2)
                .uncompletedIssueCount(2)
                .velocity(5)
                .uncompletedEstimation(5)
                .unit("STORY_POINTS")
                .build());

        mvc.perform(get(REPORT_URL, 7))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId", is(7)))
                .andExpect(jsonPath("$.sprintName", is("Sprint 7")))
                .andExpect(jsonPath("$.projectId", is(3)))
                .andExpect(jsonPath("$.startDate", is("2026-11-02T09:00:00Z")))
                .andExpect(jsonPath("$.endDate", nullValue()))
                .andExpect(jsonPath("$.historyAvailable", is(true)))
                .andExpect(jsonPath("$.initialIssueCount", is(3)))
                .andExpect(jsonPath("$.completedIssueCount", is(2)))
                .andExpect(jsonPath("$.uncompletedIssueCount", is(2)))
                .andExpect(jsonPath("$.velocity", is(5)))
                .andExpect(jsonPath("$.uncompletedEstimation", is(5)))
                .andExpect(jsonPath("$.unit", is("STORY_POINTS")));
        verify(reportService).getSprintReport(7);
    }

    @Test
    void sprintWithoutHistory_returnsNullInitialIssueCount() throws Exception {
        when(reportService.getSprintReport(8)).thenReturn(SprintReportDTO.builder()
                .sprintId(8)
                .historyAvailable(false)
                .initialIssueCount(null)
                .unit("STORY_POINTS")
                .build());

        mvc.perform(get(REPORT_URL, 8))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.historyAvailable", is(false)))
                .andExpect(jsonPath("$.initialIssueCount", nullValue()));
    }

    @Test
    void notExistingSprint_returns404() throws Exception {
        when(reportService.getSprintReport(999)).thenThrow(new ResourceNotFoundException(SPRINT_DOES_NOT_EXISTS));

        mvc.perform(get(REPORT_URL, 999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.message", is(SPRINT_DOES_NOT_EXISTS)))
                .andExpect(jsonPath("$.path", is("/api/analytics/sprints/999/report")));
    }

    @Test
    void nonNumericSprintId_returns400() throws Exception {
        mvc.perform(get(REPORT_URL, "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.path", is("/api/analytics/sprints/abc/report")));
        verifyNoInteractions(reportService);
    }
}
