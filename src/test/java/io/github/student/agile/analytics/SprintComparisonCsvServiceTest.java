
package io.github.student.agile.analytics;

import io.github.student.agile.analytics.dto.SprintComparisonDTO;
import io.github.student.agile.analytics.dto.SprintComparisonItemDTO;
import io.github.student.agile.analytics.service.SprintComparisonCsvServiceImpl;
import io.github.student.agile.analytics.service.SprintComparisonService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SprintComparisonCsvServiceTest {

    private static final String HEADER =
            "projectId,sprintId,sprintName,startDate,endDate,"
                    + "completedIssueCount,incompleteIssueCount,velocity\r\n";

    @Mock
    private SprintComparisonService sprintComparisonService;

    private SprintComparisonCsvServiceImpl csvService;

    @BeforeEach
    void setUp() {
        csvService = new SprintComparisonCsvServiceImpl(
                sprintComparisonService);
    }

    @Test
    void export_returnsHeaderAndSprintData() {

        SprintComparisonItemDTO sprint =
                SprintComparisonItemDTO.builder()
                        .sprintId(12)
                        .sprintName("Sprint 1")
                        .startDate(Instant.parse("2026-03-01T09:00:00Z"))
                        .endDate(Instant.parse("2026-03-10T15:00:00Z"))
                        .completedIssueCount(5)
                        .incompleteIssueCount(2)
                        .velocity(13)
                        .build();

        mockComparison(List.of(sprint));

        String expected = HEADER
                + "1,12,Sprint 1,2026-03-01T09:00:00Z,"
                + "2026-03-10T15:00:00Z,5,2,13\r\n";

        assertEquals(expected, csvService.export(1, null, null));
    }

    @Test
    void export_emptyComparison_returnsHeaderOnly() {

        mockComparison(List.of());

        assertEquals(HEADER, csvService.export(1, null, null));
    }

    @Test
    void export_escapesCommas() {

        mockComparison(List.of(
                createSprint(12, "Sprint, etap 1")));

        assertEquals(
                HEADER + "1,12,\"Sprint, etap 1\",,,0,0,0\r\n",
                csvService.export(1, null, null));
    }

    @Test
    void export_escapesDoubleQuotes() {

        mockComparison(List.of(
                createSprint(12, "Sprint \"Test\"")));

        assertEquals(
                HEADER + "1,12,\"Sprint \"\"Test\"\"\",,,0,0,0\r\n",
                csvService.export(1, null, null));
    }

    @Test
    void export_escapesLineFeed() {

        mockComparison(List.of(
                createSprint(12, "First line\nSecond line")));

        assertEquals(
                HEADER + "1,12,\"First line\nSecond line\",,,0,0,0\r\n",
                csvService.export(1, null, null));
    }

    @Test
    void export_escapesCarriageReturn() {

        mockComparison(List.of(
                createSprint(12, "First line\rSecond line")));

        assertEquals(
                HEADER + "1,12,\"First line\rSecond line\",,,0,0,0\r\n",
                csvService.export(1, null, null));
    }

    @Test
    void export_escapesCombinedSpecialCharacters() {

        mockComparison(List.of(
                createSprint(12, "Sprint, \"Test\"\r\nSecond line")));

        assertEquals(
                HEADER
                        + "1,12,\"Sprint, \"\"Test\"\"\r\nSecond line\",,,0,0,0\r\n",
                csvService.export(1, null, null));
    }

    @Test
    void export_preservesPolishCharacters() {

        mockComparison(List.of(
                createSprint(12, "Zażółć gęślą jaźń")));

        assertEquals(
                HEADER + "1,12,Zażółć gęślą jaźń,,,0,0,0\r\n",
                csvService.export(1, null, null));
    }

    @Test
    void export_representsNullValuesAsEmptyFields() {

        SprintComparisonItemDTO sprint =
                SprintComparisonItemDTO.builder()
                        .sprintId(12)
                        .sprintName("Legacy sprint")
                        .completedIssueCount(0)
                        .incompleteIssueCount(null)
                        .velocity(0)
                        .build();

        mockComparison(List.of(sprint));

        assertEquals(
                HEADER + "1,12,Legacy sprint,,,0,,0\r\n",
                csvService.export(1, null, null));
    }

    @Test
    void export_preservesComparisonOrdering() {

        mockComparison(List.of(
                createSprint(20, "First sprint"),
                createSprint(10, "Second sprint"),
                createSprint(15, "Third sprint")));

        String expected = HEADER
                + "1,20,First sprint,,,0,0,0\r\n"
                + "1,10,Second sprint,,,0,0,0\r\n"
                + "1,15,Third sprint,,,0,0,0\r\n";

        assertEquals(expected, csvService.export(1, null, null));
    }

    @Test
    void export_passesProjectAndDateFiltersToComparisonService() {

        LocalDate from = LocalDate.of(2026, 3, 1);
        LocalDate to = LocalDate.of(2026, 3, 31);

        when(sprintComparisonService.compare(7, from, to))
                .thenReturn(SprintComparisonDTO.builder()
                        .projectId(7)
                        .from(from)
                        .to(to)
                        .sprints(List.of())
                        .build());

        assertEquals(HEADER, csvService.export(7, from, to));

        verify(sprintComparisonService).compare(7, from, to);
        verifyNoMoreInteractions(sprintComparisonService);
    }

    private void mockComparison(
            List<SprintComparisonItemDTO> sprints) {

        when(sprintComparisonService.compare(1, null, null))
                .thenReturn(SprintComparisonDTO.builder()
                        .projectId(1)
                        .sprints(sprints)
                        .build());
    }

    private SprintComparisonItemDTO createSprint(
            Integer id, String name) {

        return SprintComparisonItemDTO.builder()
                .sprintId(id)
                .sprintName(name)
                .completedIssueCount(0)
                .incompleteIssueCount(0)
                .velocity(0)
                .build();
    }
}
