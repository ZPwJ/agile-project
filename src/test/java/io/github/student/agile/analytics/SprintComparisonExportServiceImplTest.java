package io.github.student.agile.analytics;

import io.github.student.agile.exception.definition.InvalidRequestException;
import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.resource.analytics.SprintComparisonCsvFile;
import io.github.student.agile.resource.analytics.SprintComparisonCsvWriter;
import io.github.student.agile.resource.analytics.SprintComparisonExportServiceImpl;
import io.github.student.agile.resource.analytics.SprintComparisonService;
import io.github.student.agile.resource.dto.analytics.SprintComparisonRowDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.List;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DATE_RANGE_INVALID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests of {@link SprintComparisonExportServiceImpl}: the comparison service is mocked, the CSV writer is real,
 * so the tests check the exact file content (byte order mark + CSV), the file name and the passed filters.
 */
class SprintComparisonExportServiceImplTest {

    private static final int PROJECT_ID = 3;
    private static final byte[] UTF8_BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
    private static final String HEADER =
            "projectId,sprintId,sprintName,startDate,endDate,completedIssueCount,uncompletedIssueCount,velocity\r\n";
    private static final LocalDate FROM = LocalDate.parse("2026-11-01");
    private static final LocalDate TO = LocalDate.parse("2026-11-30");

    private SprintComparisonService comparisonService;
    private SprintComparisonExportServiceImpl service;

    @BeforeEach
    void setUp() {
        comparisonService = mock(SprintComparisonService.class);
        service = new SprintComparisonExportServiceImpl(comparisonService, new SprintComparisonCsvWriter());
    }

    @Test
    void comparisonRows_areExportedAsUtf8CsvWithByteOrderMark() {
        when(comparisonService.getProjectSprints(PROJECT_ID, null, null)).thenReturn(List.of(
                row(7, "Sprint 1, login", "2026-11-02T09:00:00Z", "2026-11-16T17:30:00Z", 2, 1, 5),
                row(8, "Sprint 2 – żółw", "2026-11-16T17:30:00Z", null, 1, 1, 8)));

        SprintComparisonCsvFile file = service.exportProjectSprints(PROJECT_ID, null, null);

        assertThat(Arrays.copyOf(file.getContent(), 3)).isEqualTo(UTF8_BOM);
        assertThat(withoutBom(file.getContent())).isEqualTo(HEADER
                + "3,7,\"Sprint 1, login\",2026-11-02T09:00:00Z,2026-11-16T17:30:00Z,2,1,5\r\n"
                + "3,8,Sprint 2 – żółw,2026-11-16T17:30:00Z,,1,1,8\r\n");
        assertThat(file.getFileName()).isEqualTo("sprint-comparison-project-3.csv");
    }

    @Test
    void emptyComparison_givesByteOrderMarkAndHeaderOnly() {
        when(comparisonService.getProjectSprints(PROJECT_ID, null, null)).thenReturn(List.of());

        SprintComparisonCsvFile file = service.exportProjectSprints(PROJECT_ID, null, null);

        assertThat(file.getContent()).isEqualTo(("﻿" + HEADER).getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void dateRange_isPassedToComparisonAndAddedToFileName() {
        when(comparisonService.getProjectSprints(PROJECT_ID, FROM, TO)).thenReturn(List.of());

        SprintComparisonCsvFile file = service.exportProjectSprints(PROJECT_ID, FROM, TO);

        verify(comparisonService).getProjectSprints(PROJECT_ID, FROM, TO);
        assertThat(file.getFileName()).isEqualTo("sprint-comparison-project-3-from-2026-11-01-to-2026-11-30.csv");
    }

    @Test
    void onlyFrom_isAddedToFileName() {
        when(comparisonService.getProjectSprints(PROJECT_ID, FROM, null)).thenReturn(List.of());

        assertThat(service.exportProjectSprints(PROJECT_ID, FROM, null).getFileName())
                .isEqualTo("sprint-comparison-project-3-from-2026-11-01.csv");
    }

    @Test
    void onlyTo_isAddedToFileName() {
        when(comparisonService.getProjectSprints(PROJECT_ID, null, TO)).thenReturn(List.of());

        assertThat(service.exportProjectSprints(PROJECT_ID, null, TO).getFileName())
                .isEqualTo("sprint-comparison-project-3-to-2026-11-30.csv");
    }

    @Test
    void notExistingProject_propagatesNotFound() {
        when(comparisonService.getProjectSprints(999, null, null))
                .thenThrow(new ResourceNotFoundException(PROJECT_DOES_NOT_EXISTS));

        assertThatThrownBy(() -> service.exportProjectSprints(999, null, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage(PROJECT_DOES_NOT_EXISTS);
    }

    @Test
    void dateRangeRejectedByComparison_propagatesInvalidRequest() {
        // from after to: validated by the comparison service, so both endpoints reject it the same way
        when(comparisonService.getProjectSprints(PROJECT_ID, TO, FROM))
                .thenThrow(new InvalidRequestException(SPRINT_DATE_RANGE_INVALID));

        assertThatThrownBy(() -> service.exportProjectSprints(PROJECT_ID, TO, FROM))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage(SPRINT_DATE_RANGE_INVALID);
    }

    private static String withoutBom(byte[] content) {
        return new String(content, 3, content.length - 3, StandardCharsets.UTF_8);
    }

    private static SprintComparisonRowDTO row(int sprintId, String name, String start, String end,
                                              int completed, int uncompleted, int velocity) {
        return SprintComparisonRowDTO.builder()
                .projectId(PROJECT_ID)
                .sprintId(sprintId)
                .sprintName(name)
                .startDate(ZonedDateTime.parse(start))
                .endDate(end == null ? null : ZonedDateTime.parse(end))
                .completedIssueCount(completed)
                .uncompletedIssueCount(uncompleted)
                .velocity(velocity)
                .build();
    }
}
