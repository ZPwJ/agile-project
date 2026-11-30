package io.github.student.agile.analytics;

import io.github.student.agile.resource.analytics.SprintComparisonCsvWriter;
import io.github.student.agile.resource.dto.analytics.SprintComparisonRowDTO;
import org.junit.jupiter.api.Test;

import java.time.ZonedDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SprintComparisonCsvWriterTest {

    private static final String HEADER =
            "projectId,sprintId,sprintName,startDate,endDate,completedIssueCount,uncompletedIssueCount,velocity\r\n";
    private static final ZonedDateTime SPRINT_START = ZonedDateTime.parse("2026-11-02T09:00:00Z");
    private static final ZonedDateTime SPRINT_END = ZonedDateTime.parse("2026-11-16T17:30:00Z");

    private final SprintComparisonCsvWriter writer = new SprintComparisonCsvWriter();

    // --- structure ---

    @Test
    void emptyList_returnsOnlyHeader() {
        assertEquals(HEADER, writer.write(List.of()));
    }

    @Test
    void nullList_returnsOnlyHeader() {
        assertEquals(HEADER, writer.write(null));
    }

    @Test
    void rows_areWrittenInGivenOrderWithAllColumns() {
        List<SprintComparisonRowDTO> rows = List.of(
                row(10, "Sprint 1", SPRINT_START, SPRINT_END, 4, 1, 13),
                row(11, "Sprint 2", SPRINT_END, null, 0, 6, 0));

        String csv = writer.write(rows);

        assertEquals(HEADER
                + "7,10,Sprint 1,2026-11-02T09:00:00Z,2026-11-16T17:30:00Z,4,1,13\r\n"
                + "7,11,Sprint 2,2026-11-16T17:30:00Z,,0,6,0\r\n", csv);
    }

    // --- dates ---

    @Test
    void missingDates_areWrittenAsEmptyFields() {
        String csv = writer.write(List.of(row(10, "Planned sprint", null, null, 0, 0, 0)));

        assertEquals(HEADER + "7,10,Planned sprint,,,0,0,0\r\n", csv);
    }

    @Test
    void datesWithOffset_areWrittenInUtc() {
        ZonedDateTime startInWarsaw = ZonedDateTime.parse("2026-11-02T10:00:00+01:00[Europe/Warsaw]");

        String csv = writer.write(List.of(row(10, "Sprint 1", startInWarsaw, null, 0, 0, 0)));

        assertEquals(HEADER + "7,10,Sprint 1,2026-11-02T09:00:00Z,,0,0,0\r\n", csv);
    }

    // --- escaping (RFC 4180) ---

    @Test
    void nameWithSeparator_isQuoted() {
        String csv = writer.write(List.of(row(10, "Sprint 1, login", null, null, 0, 0, 0)));

        assertEquals(HEADER + "7,10,\"Sprint 1, login\",,,0,0,0\r\n", csv);
    }

    @Test
    void nameWithQuote_isQuotedAndQuoteIsDoubled() {
        String csv = writer.write(List.of(row(10, "Sprint \"Alpha\"", null, null, 0, 0, 0)));

        assertEquals(HEADER + "7,10,\"Sprint \"\"Alpha\"\"\",,,0,0,0\r\n", csv);
    }

    @Test
    void nameWithLineFeed_isQuotedAndLineBreakIsKept() {
        String csv = writer.write(List.of(row(10, "Sprint 1\nhotfixes", null, null, 0, 0, 0)));

        assertEquals(HEADER + "7,10,\"Sprint 1\nhotfixes\",,,0,0,0\r\n", csv);
    }

    @Test
    void nameWithCarriageReturn_isQuoted() {
        String csv = writer.write(List.of(row(10, "Sprint 1\r\nhotfixes", null, null, 0, 0, 0)));

        assertEquals(HEADER + "7,10,\"Sprint 1\r\nhotfixes\",,,0,0,0\r\n", csv);
    }

    @Test
    void nameWithoutSpecialCharacters_isNotQuoted() {
        String csv = writer.write(List.of(row(10, "Sprint 'Beta'; release", null, null, 0, 0, 0)));

        assertEquals(HEADER + "7,10,Sprint 'Beta'; release,,,0,0,0\r\n", csv);
    }

    @Test
    void missingName_isWrittenAsEmptyField() {
        String csv = writer.write(List.of(row(10, null, null, null, 0, 0, 0)));

        assertEquals(HEADER + "7,10,,,,0,0,0\r\n", csv);
    }

    // --- formula injection ---

    @Test
    void namesStartingWithFormulaCharacters_arePrefixedWithApostrophe() {
        List<SprintComparisonRowDTO> rows = List.of(
                row(1, "=HYPERLINK(\"http://example.com\")", null, null, 0, 0, 0),
                row(2, "+1", null, null, 0, 0, 0),
                row(3, "-hotfix", null, null, 0, 0, 0),
                row(4, "@admin", null, null, 0, 0, 0),
                row(5, "\tSprint", null, null, 0, 0, 0));

        String csv = writer.write(rows);

        assertEquals(HEADER
                + "7,1,\"'=HYPERLINK(\"\"http://example.com\"\")\",,,0,0,0\r\n"
                + "7,2,'+1,,,0,0,0\r\n"
                + "7,3,'-hotfix,,,0,0,0\r\n"
                + "7,4,'@admin,,,0,0,0\r\n"
                + "7,5,'\tSprint,,,0,0,0\r\n", csv);
    }

    @Test
    void formulaCharacterInsideName_isNotPrefixed() {
        String csv = writer.write(List.of(row(10, "Sprint 1 - login = done", null, null, 0, 0, 0)));

        assertEquals(HEADER + "7,10,Sprint 1 - login = done,,,0,0,0\r\n", csv);
    }

    private static SprintComparisonRowDTO row(Integer sprintId, String name, ZonedDateTime start, ZonedDateTime end,
                                              int completed, int uncompleted, int velocity) {
        return new SprintComparisonRowDTO(7, sprintId, name, start, end, completed, uncompleted, velocity);
    }
}
