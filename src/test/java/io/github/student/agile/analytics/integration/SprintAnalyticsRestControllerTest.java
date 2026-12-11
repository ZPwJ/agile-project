package io.github.student.agile.analytics.integration;

import io.github.student.agile.analytics.controller.SprintAnalyticsRestController;
import io.github.student.agile.analytics.dto.BurndownChartDTO;
import io.github.student.agile.analytics.dto.BurndownPointDTO;
import io.github.student.agile.analytics.service.SprintAnalyticsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;
import io.github.student.agile.analytics.dto.BurnupChartDTO;
import io.github.student.agile.analytics.dto.BurnupPointDTO;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class SprintAnalyticsRestControllerTest {

    private MockMvc mockMvc;

    @Mock
    private SprintAnalyticsService sprintAnalyticsService;

    @InjectMocks
    private SprintAnalyticsRestController controller;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void shouldReturnBurndownChartForSprint() throws Exception {
        Integer sprintId = 1;
        BurndownChartDTO dto = new BurndownChartDTO(
                sprintId,
                "Sprint 1",
                "STORY_POINTS",
                10,
                List.of(
                        new BurndownPointDTO(LocalDate.of(2026, 11, 1), 10),
                        new BurndownPointDTO(LocalDate.of(2026, 11, 2), 5)
                )
        );

        when(sprintAnalyticsService.getBurndownChart(sprintId)).thenReturn(dto);

        mockMvc.perform(get("/api/analytics/sprints/{sprintId}/burndown", sprintId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId").value(1))
                .andExpect(jsonPath("$.sprintName").value("Sprint 1"))
                .andExpect(jsonPath("$.unit").value("STORY_POINTS"))
                .andExpect(jsonPath("$.initialScope").value(10))
                .andExpect(jsonPath("$.points.length()").value(2))
                .andExpect(jsonPath("$.points[0].remainingWork").value(10))
                .andExpect(jsonPath("$.points[1].remainingWork").value(5));

        verify(sprintAnalyticsService).getBurndownChart(sprintId);
    }

    @Test
    void shouldReturnNotFoundWhenSprintDoesNotExist() throws Exception {
        Integer sprintId = 999;
        when(sprintAnalyticsService.getBurndownChart(sprintId))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Sprint does not exist"));

        mockMvc.perform(get("/api/analytics/sprints/{sprintId}/burndown", sprintId))
                .andExpect(status().isNotFound());

        verify(sprintAnalyticsService).getBurndownChart(sprintId);
    }

    @Test
    void shouldReturnBurnupChartForSprint() throws Exception {
        BurnupChartDTO chart = new BurnupChartDTO(
                1,
                "Sprint 1",
                "STORY_POINTS",
                List.of(
                        new BurnupPointDTO(LocalDate.of(2026, 3, 1), 0, 10),
                        new BurnupPointDTO(LocalDate.of(2026, 3, 2), 5, 10)
                )
        );

        when(sprintAnalyticsService.getBurnupChart(1)).thenReturn(chart);

        mockMvc.perform(get("/api/analytics/sprints/1/burnup"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId").value(1))
                .andExpect(jsonPath("$.sprintName").value("Sprint 1"))
                .andExpect(jsonPath("$.unit").value("STORY_POINTS"))
                .andExpect(jsonPath("$.points.length()").value(2))
                .andExpect(jsonPath("$.points[0].completed").value(0))
                .andExpect(jsonPath("$.points[0].totalScope").value(10))
                .andExpect(jsonPath("$.points[1].completed").value(5))
                .andExpect(jsonPath("$.points[1].totalScope").value(10));

        verify(sprintAnalyticsService).getBurnupChart(1);
    }

    @Test
    void shouldReturnNotFoundWhenSprintDoesNotExistForBurnup() throws Exception {
        when(sprintAnalyticsService.getBurnupChart(999))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Sprint does not exist"));

        mockMvc.perform(get("/api/analytics/sprints/999/burnup"))
                .andExpect(status().isNotFound());

        verify(sprintAnalyticsService).getBurnupChart(999);
    }
}