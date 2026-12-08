package io.github.student.agile.controller;

import com.fasterxml.jackson.databind.SerializationFeature;
import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.resource.analytics.SprintChartService;
import io.github.student.agile.resource.controller.ApiExceptionHandler;
import io.github.student.agile.resource.controller.SprintChartRestController;
import io.github.student.agile.resource.dto.analytics.BurndownPointDTO;
import io.github.student.agile.resource.dto.analytics.BurnupPointDTO;
import io.github.student.agile.resource.dto.analytics.SprintChartDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.ZonedDateTime;
import java.util.List;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Endpoint tests of the burnup and burndown endpoints with a standalone MockMvc
 * (the service is mocked, errors go through {@link ApiExceptionHandler}).
 */
class SprintChartRestControllerTest {

    private static final String BURNUP_URL = "/api/analytics/sprints/{sprintId}/burnup";
    private static final String BURNDOWN_URL = "/api/analytics/sprints/{sprintId}/burndown";

    private SprintChartService chartService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        chartService = mock(SprintChartService.class);
        mvc = MockMvcBuilders.standaloneSetup(new SprintChartRestController(chartService))
                .setControllerAdvice(new ApiExceptionHandler())
                // Standalone MockMvc does not use Spring Boot's ObjectMapper; like Boot, write dates as ISO-8601 text
                .setMessageConverters(new MappingJackson2HttpMessageConverter(Jackson2ObjectMapperBuilder.json()
                        .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                        .build()))
                .build();
    }

    @Test
    void existingSprint_returns200WithBurnupPoints() throws Exception {
        when(chartService.getBurnup(7)).thenReturn(SprintChartDTO.<BurnupPointDTO>builder()
                .sprintId(7)
                .unit("STORY_POINTS")
                .historyAvailable(true)
                .points(List.of(
                        new BurnupPointDTO(ZonedDateTime.parse("2026-11-02T09:00:00Z"), 0, 8),
                        new BurnupPointDTO(ZonedDateTime.parse("2026-11-03T00:00:00Z"), 3, 10)))
                .build());

        mvc.perform(get(BURNUP_URL, 7))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId", is(7)))
                .andExpect(jsonPath("$.unit", is("STORY_POINTS")))
                .andExpect(jsonPath("$.historyAvailable", is(true)))
                .andExpect(jsonPath("$.points", hasSize(2)))
                .andExpect(jsonPath("$.points[0].timestamp", is("2026-11-02T09:00:00Z")))
                .andExpect(jsonPath("$.points[0].completedWork", is(0)))
                .andExpect(jsonPath("$.points[0].totalScope", is(8)))
                .andExpect(jsonPath("$.points[1].timestamp", is("2026-11-03T00:00:00Z")))
                .andExpect(jsonPath("$.points[1].completedWork", is(3)))
                .andExpect(jsonPath("$.points[1].totalScope", is(10)))
                // only the fields of WF-4; the remaining work belongs to the burndown endpoint
                .andExpect(jsonPath("$.points[0].remainingWork").doesNotExist());
    }

    @Test
    void sprintWithoutHistory_returnsEmptyPoints() throws Exception {
        when(chartService.getBurnup(8)).thenReturn(SprintChartDTO.<BurnupPointDTO>builder()
                .sprintId(8)
                .unit("STORY_POINTS")
                .historyAvailable(false)
                .points(List.of())
                .build());

        mvc.perform(get(BURNUP_URL, 8))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.historyAvailable", is(false)))
                .andExpect(jsonPath("$.points", empty()));
    }

    @Test
    void notExistingSprint_returns404() throws Exception {
        when(chartService.getBurnup(999)).thenThrow(new ResourceNotFoundException(SPRINT_DOES_NOT_EXISTS));

        mvc.perform(get(BURNUP_URL, 999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.message", is(SPRINT_DOES_NOT_EXISTS)))
                .andExpect(jsonPath("$.path", is("/api/analytics/sprints/999/burnup")));
    }

    @Test
    void nonNumericSprintId_returns400() throws Exception {
        mvc.perform(get(BURNUP_URL, "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.path", is("/api/analytics/sprints/abc/burnup")));
        verifyNoInteractions(chartService);
    }

    @Test
    void existingSprint_returns200WithBurndownPoints() throws Exception {
        when(chartService.getBurndown(7)).thenReturn(SprintChartDTO.<BurndownPointDTO>builder()
                .sprintId(7)
                .unit("STORY_POINTS")
                .historyAvailable(true)
                .points(List.of(
                        new BurndownPointDTO(ZonedDateTime.parse("2026-11-02T09:00:00Z"), 8),
                        new BurndownPointDTO(ZonedDateTime.parse("2026-11-03T00:00:00Z"), 10)))
                .build());

        mvc.perform(get(BURNDOWN_URL, 7))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId", is(7)))
                .andExpect(jsonPath("$.unit", is("STORY_POINTS")))
                .andExpect(jsonPath("$.historyAvailable", is(true)))
                .andExpect(jsonPath("$.points", hasSize(2)))
                .andExpect(jsonPath("$.points[0].timestamp", is("2026-11-02T09:00:00Z")))
                .andExpect(jsonPath("$.points[0].remainingWork", is(8)))
                .andExpect(jsonPath("$.points[1].timestamp", is("2026-11-03T00:00:00Z")))
                .andExpect(jsonPath("$.points[1].remainingWork", is(10)))
                // only the fields of WF-3; completed work and scope belong to the burnup endpoint
                .andExpect(jsonPath("$.points[0].completedWork").doesNotExist())
                .andExpect(jsonPath("$.points[0].totalScope").doesNotExist());
    }

    @Test
    void sprintWithoutHistory_returnsEmptyBurndownPoints() throws Exception {
        when(chartService.getBurndown(8)).thenReturn(SprintChartDTO.<BurndownPointDTO>builder()
                .sprintId(8)
                .unit("STORY_POINTS")
                .historyAvailable(false)
                .points(List.of())
                .build());

        mvc.perform(get(BURNDOWN_URL, 8))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.historyAvailable", is(false)))
                .andExpect(jsonPath("$.points", empty()));
    }

    @Test
    void notExistingSprint_burndownReturns404() throws Exception {
        when(chartService.getBurndown(999)).thenThrow(new ResourceNotFoundException(SPRINT_DOES_NOT_EXISTS));

        mvc.perform(get(BURNDOWN_URL, 999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.message", is(SPRINT_DOES_NOT_EXISTS)))
                .andExpect(jsonPath("$.path", is("/api/analytics/sprints/999/burndown")));
    }

    @Test
    void nonNumericSprintId_burndownReturns400() throws Exception {
        mvc.perform(get(BURNDOWN_URL, "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.path", is("/api/analytics/sprints/abc/burndown")));
        verifyNoInteractions(chartService);
    }
}
