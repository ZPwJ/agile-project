package io.github.student.agile.analytics.controller;

import io.github.student.agile.analytics.dto.SprintReportDTO;
import io.github.student.agile.analytics.service.ReportService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;

class ReportRestControllerTest {

    private ReportService reportService;
    private ReportRestController reportRestController;

    @BeforeEach
    void setUp() {
        reportService = mock(ReportService.class);
        reportRestController = new ReportRestController(reportService);
    }

    @Test
    void exportSprintReportsToCsv_returnsCorrectCsvFile() {
        SprintReportDTO report = SprintReportDTO.builder()
                .projectId(1)
                .sprintId(10)
                .sprintName("Sprint testowy")
                .startDate(LocalDate.of(2026, 11, 1))
                .endDate(LocalDate.of(2026, 11, 14))
                .completedTasks(5)
                .incompleteTasks(2)
                .velocity(21)
                .build();

        when(reportService.getSprintReports(
                1,
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30)
        )).thenReturn(List.of(report));

        var response = reportRestController.exportSprintReportsToCsv(
                1,
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30)
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());

        String csv = new String(
                response.getBody(),
                StandardCharsets.UTF_8
        );

        assertTrue(csv.startsWith("\uFEFF"));
        assertTrue(csv.contains(
                "projectId,sprintId,sprintName,startDate,endDate,"
                        + "completedTasks,incompleteTasks,velocity"
        ));
        assertTrue(csv.contains(
                "1,10,Sprint testowy,2026-11-01,2026-11-14,5,2,21"
        ));

        assertEquals(
                MediaType.parseMediaType("text/csv;charset=UTF-8"),
                response.getHeaders().getContentType()
        );

        assertEquals(
                "sprint-report.csv",
                response.getHeaders()
                        .getContentDisposition()
                        .getFilename()
        );

        assertEquals(
                response.getBody().length,
                response.getHeaders().getContentLength()
        );

        verify(reportService).getSprintReports(
                1,
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30)
        );
    }

    @Test
    void exportSprintReportsToCsv_handlesEmptyReport() {
        when(reportService.getSprintReports(
                1,
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30)
        )).thenReturn(List.of());

        var response = reportRestController.exportSprintReportsToCsv(
                1,
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30)
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());

        String csv = new String(
                response.getBody(),
                StandardCharsets.UTF_8
        );

        assertTrue(csv.startsWith("\uFEFF"));
        assertTrue(csv.contains("projectId,sprintId,sprintName"));
        assertEquals(
                "projectId,sprintId,sprintName,startDate,endDate,"
                        + "completedTasks,incompleteTasks,velocity\r\n",
                csv.substring(1)
        );
    }

    @Test
    void exportSprintReportsToCsv_escapesSpecialCharacters() {
        SprintReportDTO report = SprintReportDTO.builder()
                .projectId(1)
                .sprintId(11)
                .sprintName("Sprint, \"ważny\"")
                .startDate(LocalDate.of(2026, 11, 1))
                .completedTasks(1)
                .incompleteTasks(0)
                .velocity(5)
                .build();

        when(reportService.getSprintReports(
                1,
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30)
        )).thenReturn(List.of(report));

        var response = reportRestController.exportSprintReportsToCsv(
                1,
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30)
        );

        String csv = new String(
                response.getBody(),
                StandardCharsets.UTF_8
        );

        assertTrue(csv.contains("\"Sprint, \"\"ważny\"\"\""));
    }

    @Test
    void exportSprintReportsToCsv_rejectsInvalidProjectId() {
        assertThrows(
                ResponseStatusException.class,
                () -> reportRestController.exportSprintReportsToCsv(
                        0,
                        LocalDate.of(2026, 11, 1),
                        LocalDate.of(2026, 11, 30)
                )
        );

        verifyNoInteractions(reportService);
    }

    @Test
    void getSprintReports_rejectsInvalidProjectId() {
        assertThrows(
                ResponseStatusException.class,
                () -> reportRestController.getSprintReports(
                        -1,
                        LocalDate.of(2026, 11, 1),
                        LocalDate.of(2026, 11, 30)
                )
        );

        verifyNoInteractions(reportService);
    }
}
