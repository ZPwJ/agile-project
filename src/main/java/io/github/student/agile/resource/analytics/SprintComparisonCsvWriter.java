package io.github.student.agile.resource.analytics;

import io.github.student.agile.resource.dto.analytics.SprintComparisonRowDTO;
import org.springframework.stereotype.Component;

import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Writes the sprint comparison (WF-5) as CSV text for the export (WF-7).
 *
 * <p>Format (RFC 4180): comma separator, CRLF line endings, a header row, one row per sprint in the order
 * of the given list. A value containing a comma, a double quote, CR or LF is enclosed in double quotes
 * and its double quotes are doubled. Dates are ISO-8601 date-times in UTC (e.g. {@code 2026-11-02T09:00:00Z}),
 * a missing value is an empty field. A sprint name starting with {@code =}, {@code +}, {@code -}, {@code @},
 * a tab or CR is prefixed with {@code '} so that spreadsheets do not run it as a formula (CSV injection).
 * See docs/sprint-analytics.md, section "CSV export format".</p>
 */
@Component
public class SprintComparisonCsvWriter {

    static final String SEPARATOR = ",";
    static final String LINE_END = "\r\n";
    static final String FORMULA_GUARD = "'";
    static final String HEADER = String.join(SEPARATOR,
            "projectId",
            "sprintId",
            "sprintName",
            "startDate",
            "endDate",
            "completedIssueCount",
            "uncompletedIssueCount",
            "velocity");

    /**
     * @param rows comparison rows; {@code null} or an empty list gives only the header row
     * @return CSV text, every row (including the last one) terminated by CRLF
     */
    public String write(List<SprintComparisonRowDTO> rows) {
        StringBuilder csv = new StringBuilder(HEADER).append(LINE_END);
        if (rows != null) {
            rows.forEach(row -> csv.append(toCsvRow(row)).append(LINE_END));
        }
        return csv.toString();
    }

    private static String toCsvRow(SprintComparisonRowDTO row) {
        return String.join(SEPARATOR,
                format(row.projectId()),
                format(row.sprintId()),
                escape(guardFormula(row.sprintName())),
                format(row.startDate()),
                format(row.endDate()),
                format(row.completedIssueCount()),
                format(row.uncompletedIssueCount()),
                format(row.velocity()));
    }

    private static String format(Integer value) {
        return value == null ? "" : value.toString();
    }

    private static String format(ZonedDateTime value) {
        return value == null ? "" : value.withZoneSameInstant(ZoneOffset.UTC).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    /**
     * Prefixes text that a spreadsheet would interpret as a formula with {@code '}, as recommended by OWASP
     * for CSV injection. Only free text (the sprint name) is guarded; numbers and dates never start with these characters.
     */
    static String guardFormula(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        char first = value.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            return FORMULA_GUARD + value;
        }
        return value;
    }

    /**
     * Encloses the value in double quotes when it contains a separator, a double quote or a line break
     * and doubles the double quotes inside it (RFC 4180, section 2).
     */
    static String escape(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(SEPARATOR) || value.contains("\"") || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
