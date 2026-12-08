package io.github.student.agile.resource.service.csv;

import io.github.student.agile.resource.dto.ProjectSprintComparisonDTO;
import io.github.student.agile.resource.dto.SprintComparisonItemDTO;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SprintComparisonCsvExporterTest {

    private static final String HEADER_LINE =
            "projectId,sprintId,sprintName,startDate,endDate,completedIssues,uncompletedIssues,velocity\r\n";

    private static final ZoneId WARSAW = ZoneId.of("Europe/Warsaw");

    private final SprintComparisonCsvExporter exporter = new SprintComparisonCsvExporter();

    @Test
    void export_emptySprintList_returnsHeaderOnly() {
        assertThat(exporter.export(comparison(List.of()))).isEqualTo(HEADER_LINE);
    }

    @Test
    void export_nullSprintList_returnsHeaderOnly() {
        assertThat(exporter.export(comparison(null))).isEqualTo(HEADER_LINE);
    }

    @Test
    void export_headerContainsAllRequiredColumnsInOrder() {
        String firstLine = exporter.export(comparison(List.of())).split("\r\n")[0];

        assertThat(firstLine.split(",")).containsExactly(
                "projectId", "sprintId", "sprintName", "startDate", "endDate",
                "completedIssues", "uncompletedIssues", "velocity");
    }

    @Test
    void export_mapsRequiredFieldsAndFormatsDatesAsIsoUtc() {
        SprintComparisonItemDTO sprint = item(21, "Sprint 1",
                ZonedDateTime.of(2026, 11, 2, 9, 0, 0, 0, WARSAW),
                ZonedDateTime.of(2026, 11, 15, 17, 30, 0, 0, WARSAW),
                5, 2, 13);

        String csv = exporter.export(comparison(List.of(sprint)));

        assertThat(csv).isEqualTo(HEADER_LINE
                + "7,21,Sprint 1,2026-11-02T08:00:00Z,2026-11-15T16:30:00Z,5,2,13\r\n");
    }

    @Test
    void export_dateInSummerTime_isConvertedToUtc() {
        SprintComparisonItemDTO sprint = item(2, "Summer",
                ZonedDateTime.of(2026, 7, 1, 10, 0, 0, 0, WARSAW), null, 0, 0, 0);

        assertThat(exporter.export(comparison(List.of(sprint)))).contains(",2026-07-01T08:00:00Z,");
    }

    @Test
    void export_missingValues_produceEmptyFieldsButKeepColumnCount() {
        SprintComparisonItemDTO sprint = SprintComparisonItemDTO.builder().projectId(7).sprintId(4).build();

        String dataLine = exporter.export(comparison(List.of(sprint))).split("\r\n")[1];

        assertThat(dataLine).isEqualTo("7,4,,,,,,");
    }

    @Test
    void export_sprintNameWithSpecialCharacters_isEscaped() {
        SprintComparisonItemDTO sprint = item(9, "Release \"2.0\", hotfix\nnight", null, null, 1, 0, 3);

        String csv = exporter.export(comparison(List.of(sprint)));

        assertThat(csv).isEqualTo(HEADER_LINE + "7,9,\"Release \"\"2.0\"\", hotfix\nnight\",,,1,0,3\r\n");
    }

    @Test
    void export_keepsOrderReturnedByComparisonService() {
        List<SprintComparisonItemDTO> sprints = List.of(
                item(30, "C", null, null, 0, 0, 0),
                item(10, "A", null, null, 0, 0, 0),
                item(20, "B", null, null, 0, 0, 0));

        String[] lines = exporter.export(comparison(sprints)).split("\r\n");

        assertThat(lines).hasSize(4);
        assertThat(lines[1]).startsWith("7,30,C");
        assertThat(lines[2]).startsWith("7,10,A");
        assertThat(lines[3]).startsWith("7,20,B");
    }

    @Test
    void exportAsUtf8Bytes_startsWithBomAndEncodesNonAsciiCharacters() {
        ProjectSprintComparisonDTO comparison = comparison(List.of(item(2, "Sprint żółwia", null, null, 0, 0, 0)));

        byte[] bytes = exporter.exportAsUtf8Bytes(comparison);

        assertThat(bytes[0]).isEqualTo((byte) 0xEF);
        assertThat(bytes[1]).isEqualTo((byte) 0xBB);
        assertThat(bytes[2]).isEqualTo((byte) 0xBF);
        assertThat(new String(bytes, StandardCharsets.UTF_8))
                .isEqualTo(SprintComparisonCsvExporter.UTF8_BOM + exporter.export(comparison))
                .contains("Sprint żółwia");
    }

    @Test
    void buildFileName_withoutDates_containsOnlyProject() {
        assertThat(exporter.buildFileName(comparison(null, null)))
                .isEqualTo("sprint-comparison-project-7.csv");
    }

    @Test
    void buildFileName_withFullRange_containsBothDates() {
        assertThat(exporter.buildFileName(comparison(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31))))
                .isEqualTo("sprint-comparison-project-7_from-2026-01-01_to-2026-03-31.csv");
    }

    @Test
    void buildFileName_withOpenRange_containsOnlyGivenBound() {
        assertThat(exporter.buildFileName(comparison(LocalDate.of(2026, 1, 1), null)))
                .isEqualTo("sprint-comparison-project-7_from-2026-01-01.csv");
        assertThat(exporter.buildFileName(comparison(null, LocalDate.of(2026, 3, 31))))
                .isEqualTo("sprint-comparison-project-7_to-2026-03-31.csv");
    }

    private static ProjectSprintComparisonDTO comparison(List<SprintComparisonItemDTO> sprints) {
        return ProjectSprintComparisonDTO.builder().projectId(7).projectName("Project").sprints(sprints).build();
    }

    private static ProjectSprintComparisonDTO comparison(LocalDate from, LocalDate to) {
        return ProjectSprintComparisonDTO.builder().projectId(7).from(from).to(to).sprints(List.of()).build();
    }

    private static SprintComparisonItemDTO item(Integer sprintId, String name, ZonedDateTime start, ZonedDateTime end,
                                                int completed, int uncompleted, int velocity) {
        return SprintComparisonItemDTO.builder()
                .projectId(7)
                .sprintId(sprintId)
                .sprintName(name)
                .startDate(start)
                .endDate(end)
                .completedIssues(completed)
                .uncompletedIssues(uncompleted)
                .velocity(velocity)
                .build();
    }
}