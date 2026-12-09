package io.github.student.agile.service;

import io.github.student.agile.exception.definition.InvalidDateRangeException;
import io.github.student.agile.exception.definition.ProjectNotFoundException;
import io.github.student.agile.export.CsvWriter;
import io.github.student.agile.resource.dto.SprintSummaryDTO;
import io.github.student.agile.resource.service.SprintSummaryCsvServiceImpl;
import io.github.student.agile.resource.service.SprintSummaryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.ZonedDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class SprintSummaryCsvServiceTest {

    private static final Integer PROJECT_ID = 7;
    private static final String HEADER_LINE =
            "projectId,sprintId,name,startDate,startedAt,endedAt,completedIssues,uncompletedIssues,velocity\r\n";
    private static final ZonedDateTime START_DATE = ZonedDateTime.parse("2026-01-05T09:00:00Z");
    private static final ZonedDateTime STARTED_AT = ZonedDateTime.parse("2026-01-05T10:00:00Z");
    private static final ZonedDateTime ENDED_AT = ZonedDateTime.parse("2026-01-19T10:00:00Z");
    private static final ZonedDateTime NO_FROM = null;
    private static final ZonedDateTime NO_TO = null;
    private static final ZonedDateTime RANGE_FROM = ZonedDateTime.parse("2026-02-01T00:00:00Z");
    private static final ZonedDateTime RANGE_TO = ZonedDateTime.parse("2026-02-28T00:00:00Z");

    @Mock
    private SprintSummaryService sprintSummaryService;

    @Spy
    private CsvWriter csvWriter;

    @InjectMocks
    private SprintSummaryCsvServiceImpl sprintSummaryCsvService;

    @Test
    @DisplayName("given project without sprints, when exporting sprints summary, then only the header line is written")
    void shouldWriteOnlyHeaderWhenProjectHasNoSprints() {
        given(sprintSummaryService.getProjectSprintsSummary(PROJECT_ID, NO_FROM, NO_TO)).willReturn(List.of());

        String csv = sprintSummaryCsvService.exportProjectSprintsSummary(PROJECT_ID, NO_FROM, NO_TO);

        assertThat(csv).isEqualTo(HEADER_LINE);
    }

    @Test
    @DisplayName("given finished sprint in summary, when exporting sprints summary, then the row starts with project id and keeps all summary fields")
    void shouldWriteProjectIdAndSummaryFieldsWhenSprintIsFinished() {
        given(sprintSummaryService.getProjectSprintsSummary(PROJECT_ID, NO_FROM, NO_TO)).willReturn(List.of(
                new SprintSummaryDTO(3, "Sprint 1", START_DATE, STARTED_AT, ENDED_AT, 4, 1, 21)));

        String csv = sprintSummaryCsvService.exportProjectSprintsSummary(PROJECT_ID, NO_FROM, NO_TO);

        assertThat(csv).isEqualTo(HEADER_LINE
                + "7,3,Sprint 1,2026-01-05T09:00:00Z,2026-01-05T10:00:00Z,2026-01-19T10:00:00Z,4,1,21\r\n");
    }

    @Test
    @DisplayName("given sprint not started yet, when exporting sprints summary, then missing dates are written as empty cells")
    void shouldWriteEmptyCellsWhenSprintHasNoActualDates() {
        given(sprintSummaryService.getProjectSprintsSummary(PROJECT_ID, NO_FROM, NO_TO)).willReturn(List.of(
                new SprintSummaryDTO(3, "Sprint 1", START_DATE, null, null, 0, 2, 0)));

        String csv = sprintSummaryCsvService.exportProjectSprintsSummary(PROJECT_ID, NO_FROM, NO_TO);

        assertThat(csv).isEqualTo(HEADER_LINE + "7,3,Sprint 1,2026-01-05T09:00:00Z,,,0,2,0\r\n");
    }

    @Test
    @DisplayName("given many sprints in summary, when exporting sprints summary, then rows keep the summary order")
    void shouldKeepSummaryOrderWhenProjectHasManySprints() {
        given(sprintSummaryService.getProjectSprintsSummary(PROJECT_ID, NO_FROM, NO_TO)).willReturn(List.of(
                new SprintSummaryDTO(5, "Earlier", START_DATE, null, null, 0, 0, 0),
                new SprintSummaryDTO(2, "Later", null, null, null, 0, 0, 0)));

        String csv = sprintSummaryCsvService.exportProjectSprintsSummary(PROJECT_ID, NO_FROM, NO_TO);

        assertThat(csv).isEqualTo(HEADER_LINE
                + "7,5,Earlier,2026-01-05T09:00:00Z,,,0,0,0\r\n"
                + "7,2,Later,,,,0,0,0\r\n");
    }

    @Test
    @DisplayName("given sprint name starting with a formula, when exporting sprints summary, then the name is neutralized")
    void shouldNeutralizeSprintNameWhenNameStartsWithFormula() {
        given(sprintSummaryService.getProjectSprintsSummary(PROJECT_ID, NO_FROM, NO_TO)).willReturn(List.of(
                new SprintSummaryDTO(3, "=HYPERLINK(\"x\")", null, null, null, 0, 0, 0)));

        String csv = sprintSummaryCsvService.exportProjectSprintsSummary(PROJECT_ID, NO_FROM, NO_TO);

        assertThat(csv).isEqualTo(HEADER_LINE + "7,3,\"'=HYPERLINK(\"\"x\"\")\",,,,0,0,0\r\n");
    }

    @Test
    @DisplayName("given date range, when exporting sprints summary, then only sprints of the summary for that range are written")
    void shouldWriteSprintsOfSummaryForRangeWhenDateRangeIsGiven() {
        given(sprintSummaryService.getProjectSprintsSummary(PROJECT_ID, RANGE_FROM, RANGE_TO)).willReturn(List.of(
                new SprintSummaryDTO(4, "In range", START_DATE, null, null, 0, 1, 0)));

        String csv = sprintSummaryCsvService.exportProjectSprintsSummary(PROJECT_ID, RANGE_FROM, RANGE_TO);

        assertThat(csv).isEqualTo(HEADER_LINE + "7,4,In range,2026-01-05T09:00:00Z,,,0,1,0\r\n");
    }

    @Test
    @DisplayName("given from date later than to date, when exporting sprints summary, then invalid date range exception is thrown")
    void shouldThrowInvalidDateRangeExceptionWhenFromIsLaterThanTo() {
        given(sprintSummaryService.getProjectSprintsSummary(PROJECT_ID, RANGE_TO, RANGE_FROM)).willThrow(new InvalidDateRangeException());

        Throwable thrown = catchThrowable(() -> sprintSummaryCsvService.exportProjectSprintsSummary(PROJECT_ID, RANGE_TO, RANGE_FROM));

        assertThat(thrown).isInstanceOf(InvalidDateRangeException.class);
    }

    @Test
    @DisplayName("given project that does not exist, when exporting sprints summary, then project not found exception is thrown")
    void shouldThrowProjectNotFoundExceptionWhenProjectDoesNotExist() {
        given(sprintSummaryService.getProjectSprintsSummary(PROJECT_ID, NO_FROM, NO_TO)).willThrow(new ProjectNotFoundException());

        Throwable thrown = catchThrowable(() -> sprintSummaryCsvService.exportProjectSprintsSummary(PROJECT_ID, NO_FROM, NO_TO));

        assertThat(thrown).isInstanceOf(ProjectNotFoundException.class);
    }
}
