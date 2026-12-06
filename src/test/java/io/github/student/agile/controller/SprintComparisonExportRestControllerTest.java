package io.github.student.agile.controller;

import com.fasterxml.jackson.databind.SerializationFeature;
import io.github.student.agile.exception.definition.InvalidRequestException;
import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.resource.analytics.SprintComparisonCsvWriter;
import io.github.student.agile.resource.analytics.SprintComparisonExportServiceImpl;
import io.github.student.agile.resource.analytics.SprintComparisonService;
import io.github.student.agile.resource.controller.ApiExceptionHandler;
import io.github.student.agile.resource.controller.SprintComparisonRestController;
import io.github.student.agile.resource.dto.analytics.SprintComparisonRowDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.converter.ByteArrayHttpMessageConverter;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.INVALID_DATE_PARAMETER;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DATE_RANGE_INVALID;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Endpoint tests of {@code GET /api/analytics/projects/{projectId}/sprints/export.csv} with a standalone MockMvc:
 * the comparison service is mocked, the export service and the CSV writer are real, errors go through
 * {@link ApiExceptionHandler}.
 */
class SprintComparisonExportRestControllerTest {

    private static final String EXPORT_URL = "/api/analytics/projects/{projectId}/sprints/export.csv";
    private static final int PROJECT_ID = 3;
    private static final String HEADER =
            "projectId,sprintId,sprintName,startDate,endDate,completedIssueCount,uncompletedIssueCount,velocity\r\n";

    private SprintComparisonService comparisonService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        comparisonService = mock(SprintComparisonService.class);
        SprintComparisonExportServiceImpl exportService =
                new SprintComparisonExportServiceImpl(comparisonService, new SprintComparisonCsvWriter());
        mvc = MockMvcBuilders.standaloneSetup(new SprintComparisonRestController(comparisonService, exportService))
                .setControllerAdvice(new ApiExceptionHandler())
                // Standalone MockMvc does not use Spring Boot's converters: byte[] for the file, Jackson for errors
                .setMessageConverters(new ByteArrayHttpMessageConverter(),
                        new MappingJackson2HttpMessageConverter(Jackson2ObjectMapperBuilder.json()
                                .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                                .build()))
                .build();
    }

    // --- file and headers ---

    @Test
    void existingProject_returnsCsvAttachment() throws Exception {
        when(comparisonService.getProjectSprints(PROJECT_ID, null, null)).thenReturn(List.of(
                SprintComparisonRowDTO.builder()
                        .projectId(PROJECT_ID)
                        .sprintId(7)
                        .sprintName("Sprint \"Alpha\"")
                        .startDate(ZonedDateTime.parse("2026-11-02T09:00:00Z"))
                        .endDate(ZonedDateTime.parse("2026-11-16T17:30:00Z"))
                        .completedIssueCount(2)
                        .uncompletedIssueCount(1)
                        .velocity(5)
                        .build()));

        mvc.perform(get(EXPORT_URL, PROJECT_ID))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"sprint-comparison-project-3.csv\""))
                .andExpect(content().bytes(csv(HEADER
                        + "3,7,\"Sprint \"\"Alpha\"\"\",2026-11-02T09:00:00Z,2026-11-16T17:30:00Z,2,1,5\r\n")));
    }

    @Test
    void emptyComparison_returnsHeaderOnly() throws Exception {
        when(comparisonService.getProjectSprints(PROJECT_ID, null, null)).thenReturn(List.of());

        mvc.perform(get(EXPORT_URL, PROJECT_ID))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(content().bytes(csv(HEADER)));
    }

    // --- filters ---

    @Test
    void dateRange_isPassedToComparisonAndAddedToFileName() throws Exception {
        LocalDate from = LocalDate.parse("2026-11-01");
        LocalDate to = LocalDate.parse("2026-11-30");
        when(comparisonService.getProjectSprints(PROJECT_ID, from, to)).thenReturn(List.of());

        mvc.perform(get(EXPORT_URL, PROJECT_ID).param("from", "2026-11-01").param("to", "2026-11-30"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"sprint-comparison-project-3-from-2026-11-01-to-2026-11-30.csv\""));
        verify(comparisonService).getProjectSprints(PROJECT_ID, from, to);
    }

    @Test
    void onlyFrom_isPassedToComparison() throws Exception {
        LocalDate from = LocalDate.parse("2026-11-01");
        when(comparisonService.getProjectSprints(PROJECT_ID, from, null)).thenReturn(List.of());

        mvc.perform(get(EXPORT_URL, PROJECT_ID).param("from", "2026-11-01"))
                .andExpect(status().isOk());
        verify(comparisonService).getProjectSprints(PROJECT_ID, from, null);
    }

    @Test
    void dateRangeRejectedByComparison_returns400Json() throws Exception {
        LocalDate from = LocalDate.parse("2026-11-30");
        LocalDate to = LocalDate.parse("2026-11-01");
        when(comparisonService.getProjectSprints(PROJECT_ID, from, to))
                .thenThrow(new InvalidRequestException(SPRINT_DATE_RANGE_INVALID));

        mvc.perform(get(EXPORT_URL, PROJECT_ID).param("from", "2026-11-30").param("to", "2026-11-01"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(header().doesNotExist(HttpHeaders.CONTENT_DISPOSITION))
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", is(SPRINT_DATE_RANGE_INVALID)))
                .andExpect(jsonPath("$.path", is("/api/analytics/projects/3/sprints/export.csv")));
    }

    // --- invalid parameters and errors ---

    @ParameterizedTest
    @ValueSource(strings = {"abc", "2026-13-01", "01.11.2026", "2026-11-01T00:00:00Z"})
    void invalidDate_returns400JsonWithoutCallingComparison(String invalidDate) throws Exception {
        mvc.perform(get(EXPORT_URL, PROJECT_ID).param("to", invalidDate))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.message", is(INVALID_DATE_PARAMETER.formatted("to"))))
                .andExpect(jsonPath("$.path", is("/api/analytics/projects/3/sprints/export.csv")));
        verifyNoInteractions(comparisonService);
    }

    @Test
    void nonNumericProjectId_returns400Json() throws Exception {
        mvc.perform(get(EXPORT_URL, "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.path", is("/api/analytics/projects/abc/sprints/export.csv")));
        verifyNoInteractions(comparisonService);
    }

    @Test
    void notExistingProject_returns404Json() throws Exception {
        when(comparisonService.getProjectSprints(999, null, null))
                .thenThrow(new ResourceNotFoundException(PROJECT_DOES_NOT_EXISTS));

        mvc.perform(get(EXPORT_URL, 999))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(header().doesNotExist(HttpHeaders.CONTENT_DISPOSITION))
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.message", is(PROJECT_DOES_NOT_EXISTS)))
                .andExpect(jsonPath("$.path", is("/api/analytics/projects/999/sprints/export.csv")));
    }

    @Test
    void notExistingProject_withBrowserAcceptHeader_returns404Json() throws Exception {
        when(comparisonService.getProjectSprints(999, null, null))
                .thenThrow(new ResourceNotFoundException(PROJECT_DOES_NOT_EXISTS));

        mvc.perform(get(EXPORT_URL, 999).header(HttpHeaders.ACCEPT, "text/csv,*/*;q=0.8"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.message", is(PROJECT_DOES_NOT_EXISTS)));
    }

    @Test
    void notExistingProject_withAcceptTextCsvOnly_returns404Json() throws Exception {
        when(comparisonService.getProjectSprints(999, null, null))
                .thenThrow(new ResourceNotFoundException(PROJECT_DOES_NOT_EXISTS));

        mvc.perform(get(EXPORT_URL, 999).accept("text/csv"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(header().doesNotExist(HttpHeaders.CONTENT_DISPOSITION))
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.message", is(PROJECT_DOES_NOT_EXISTS)))
                .andExpect(jsonPath("$.path", is("/api/analytics/projects/999/sprints/export.csv")));
    }

    @Test
    void invalidDate_withAcceptTextCsvOnly_returns400Json() throws Exception {
        mvc.perform(get(EXPORT_URL, PROJECT_ID).param("from", "abc").accept("text/csv"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status", is(400)));
        verifyNoInteractions(comparisonService);
    }

    /** Expected file content: UTF-8 with a byte order mark. */
    private static byte[] csv(String text) {
        return ("﻿" + text).getBytes(StandardCharsets.UTF_8);
    }
}
