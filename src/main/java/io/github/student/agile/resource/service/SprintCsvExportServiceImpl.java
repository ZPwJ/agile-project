package io.github.student.agile.resource.service;

import io.github.student.agile.resource.dto.SprintComparisonDTO;
import io.github.student.agile.resource.dto.SprintFilter;
import io.github.student.agile.resource.dto.SprintSummaryDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

/**
 * Writes the result of {@link SprintComparisonService}, so access checks, the date filter,
 * the order and the metrics are the same as in the comparison.
 */
@Service
@RequiredArgsConstructor
public class SprintCsvExportServiceImpl implements SprintCsvExportService {

    private static final String HEADER = CsvWriter.row("projectID", "sprintID", "sprintName", "startedAt",
            "endedAt", "completedIssueCount", "uncompletedIssueCount", "velocity");

    private final SprintComparisonService sprintComparisonService;

    @Override
    public byte[] export(Integer projectID, SprintFilter filter) {
        SprintComparisonDTO comparison = sprintComparisonService.compare(projectID, filter);
        StringBuilder csv = new StringBuilder(HEADER);
        for (SprintSummaryDTO sprint : comparison.sprints()) {
            csv.append(CsvWriter.row(comparison.projectID(), sprint.sprintID(), sprint.sprintName(),
                    sprint.startedAt(), sprint.endedAt(), sprint.completedIssueCount(),
                    sprint.uncompletedIssueCount(), sprint.velocity()));
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }
}
