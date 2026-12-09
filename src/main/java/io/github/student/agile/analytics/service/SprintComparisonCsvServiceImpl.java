
package io.github.student.agile.analytics.service;

import io.github.student.agile.analytics.dto.SprintComparisonDTO;
import io.github.student.agile.analytics.dto.SprintComparisonItemDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.StringJoiner;

/**
 * CSV export of sprint comparison (WF-7).
 * Reuses sprint comparison data, filtering, ordering
 * and project access control.
 *
 * CSV formatting follows RFC 4180:
 * comma-separated fields, CRLF line endings
 * and escaping of special characters.
 */
@Service
@RequiredArgsConstructor
public class SprintComparisonCsvServiceImpl
        implements SprintComparisonCsvService {

    private static final String HEADER =
            "projectId,sprintId,sprintName,startDate,endDate,"
                    + "completedIssueCount,incompleteIssueCount,velocity";

    private static final String LINE_SEPARATOR = "\r\n";

    private final SprintComparisonService sprintComparisonService;

    @Override
    public String export(Integer projectId, LocalDate from, LocalDate to) {

        SprintComparisonDTO comparison =
                sprintComparisonService.compare(projectId, from, to);

        StringBuilder csv = new StringBuilder();

        csv.append(HEADER).append(LINE_SEPARATOR);

        for (SprintComparisonItemDTO sprint : comparison.getSprints()) {
            csv.append(toCsvRow(comparison.getProjectId(), sprint))
                    .append(LINE_SEPARATOR);
        }

        return csv.toString();
    }

    private String toCsvRow(
            Integer projectId, SprintComparisonItemDTO sprint) {

        return new StringJoiner(",")
                .add(formatValue(projectId))
                .add(formatValue(sprint.getSprintId()))
                .add(formatValue(sprint.getSprintName()))
                .add(formatValue(sprint.getStartDate()))
                .add(formatValue(sprint.getEndDate()))
                .add(formatValue(sprint.getCompletedIssueCount()))
                .add(formatValue(sprint.getIncompleteIssueCount()))
                .add(formatValue(sprint.getVelocity()))
                .toString();
    }

    private String formatValue(Object value) {

        if (value == null) {
            return "";
        }

        String text = value.toString();

        boolean requiresEscaping =
                text.contains(",")
                        || text.contains("\"")
                        || text.contains("\r")
                        || text.contains("\n");

        if (requiresEscaping) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }

        return text;
    }
}
