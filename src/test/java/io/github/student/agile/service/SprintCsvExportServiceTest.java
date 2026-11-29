package io.github.student.agile.service;

import io.github.student.agile.resource.dto.SprintComparisonDTO;
import io.github.student.agile.resource.dto.SprintFilter;
import io.github.student.agile.resource.dto.SprintReportDTO;
import io.github.student.agile.resource.dto.SprintSummaryDTO;
import io.github.student.agile.resource.service.SprintComparisonService;
import io.github.student.agile.resource.service.SprintCsvExportServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@ExtendWith(MockitoExtension.class)
class SprintCsvExportServiceTest {

    private static final int PROJECT_ID = 7;
    private static final String HEADER =
            "projectID,sprintID,sprintName,startedAt,endedAt,completedIssueCount,uncompletedIssueCount,velocity\r\n";
    private static final SprintFilter NOVEMBER = SprintFilter.of("2026-11-01", "2026-11-30");

    @Mock
    private SprintComparisonService comparisonService;
    @InjectMocks
    private SprintCsvExportServiceImpl service;

    @Test
    void writesOneEscapedRowPerSprintInComparisonOrder() {
        when(comparisonService.compare(PROJECT_ID, NOVEMBER)).thenReturn(comparison(
                summary(1, "Sprint, \"beta\"\ndruga linia", SprintReportDTO.Status.COMPLETED,
                        "2026-11-02T08:00:00Z", "2026-11-16T16:00:00Z", 2, 1, 8L),
                summary(2, "Plain", SprintReportDTO.Status.ACTIVE, "2026-11-20T08:00:00Z", null, 0, 3, 0L)));

        assertEquals(HEADER
                        + "7,1,\"Sprint, \"\"beta\"\"\ndruga linia\",2026-11-02T08:00:00Z,2026-11-16T16:00:00Z,2,1,8\r\n"
                        + "7,2,Plain,2026-11-20T08:00:00Z,,0,3,0\r\n",
                export(NOVEMBER));
    }

    @Test
    void unknownDatesAndMetricsGiveEmptyFields() {
        when(comparisonService.compare(PROJECT_ID, NOVEMBER)).thenReturn(comparison(
                summary(3, "Legacy", SprintReportDTO.Status.COMPLETED, null, "2026-11-15T16:00:00Z", null, null, null)));

        assertEquals(HEADER + "7,3,Legacy,,2026-11-15T16:00:00Z,,,\r\n", export(NOVEMBER));
    }

    @Test
    void emptyComparisonGivesOnlyTheHeader() {
        when(comparisonService.compare(PROJECT_ID, NOVEMBER)).thenReturn(comparison());

        assertEquals(HEADER, export(NOVEMBER));
    }

    @Test
    void filterIsPassedToTheComparisonUnchanged() {
        SprintFilter onlyFrom = SprintFilter.of("2026-11-10", null);
        when(comparisonService.compare(PROJECT_ID, onlyFrom)).thenReturn(comparison());

        export(onlyFrom);

        verify(comparisonService).compare(PROJECT_ID, onlyFrom);
    }

    @Test
    void comparisonErrorsAreNotHidden() {
        ResponseStatusException notFound = new ResponseStatusException(NOT_FOUND, "Project with given ID does not exists");
        when(comparisonService.compare(PROJECT_ID, NOVEMBER)).thenThrow(notFound);

        assertSame(notFound, assertThrows(ResponseStatusException.class, () -> service.export(PROJECT_ID, NOVEMBER)));
    }

    @Test
    void outputIsUtf8WithoutByteOrderMark() {
        when(comparisonService.compare(PROJECT_ID, NOVEMBER)).thenReturn(comparison(
                summary(4, "Sprint zażółć", SprintReportDTO.Status.ACTIVE, "2026-11-20T08:00:00Z", null, 0, 0, 0L)));

        byte[] csv = service.export(PROJECT_ID, NOVEMBER);

        assertEquals('p', csv[0]);
        assertEquals(HEADER + "7,4,Sprint zażółć,2026-11-20T08:00:00Z,,0,0,0\r\n", new String(csv, StandardCharsets.UTF_8));
    }

    private String export(SprintFilter filter) {
        return new String(service.export(PROJECT_ID, filter), StandardCharsets.UTF_8);
    }

    private static SprintComparisonDTO comparison(SprintSummaryDTO... sprints) {
        return new SprintComparisonDTO(PROJECT_ID, "STORY_POINTS", List.of(sprints));
    }

    private static SprintSummaryDTO summary(int id, String name, SprintReportDTO.Status status, String startedAt,
                                            String endedAt, Integer completed, Integer uncompleted, Long velocity) {
        return new SprintSummaryDTO(id, name, status, startedAt == null ? null : Instant.parse(startedAt),
                endedAt == null ? null : Instant.parse(endedAt), completed, uncompleted, velocity,
                completed != null);
    }
}
