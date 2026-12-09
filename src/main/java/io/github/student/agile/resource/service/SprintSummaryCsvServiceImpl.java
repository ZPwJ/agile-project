package io.github.student.agile.resource.service;

import io.github.student.agile.export.CsvWriter;
import io.github.student.agile.resource.dto.SprintSummaryDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SprintSummaryCsvServiceImpl implements SprintSummaryCsvService {

    private static final List<String> HEADERS = List.of(
            "projectId", "sprintId", "name", "startDate", "startedAt", "endedAt",
            "completedIssues", "uncompletedIssues", "velocity");

    private final SprintSummaryService sprintSummaryService;
    private final CsvWriter csvWriter;

    @Override
    public String exportProjectSprintsSummary(Integer projectID, ZonedDateTime from, ZonedDateTime to) {
        List<List<Object>> rows = sprintSummaryService.getProjectSprintsSummary(projectID, from, to).stream()
                .map(summary -> toRow(projectID, summary))
                .toList();
        return csvWriter.write(HEADERS, rows);
    }

    private static List<Object> toRow(Integer projectID, SprintSummaryDTO summary) {
        return Arrays.asList(
                projectID,
                summary.id(),
                summary.name(),
                summary.startDate(),
                summary.startedAt(),
                summary.endedAt(),
                summary.completedIssues(),
                summary.uncompletedIssues(),
                summary.velocity());
    }
}
