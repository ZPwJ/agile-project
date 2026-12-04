package io.github.student.agile.resource.analytics;

import io.github.student.agile.resource.dto.analytics.SprintComparisonRowDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

/**
 * Builds the CSV file from the sprint comparison. Filters, validation and errors (400, 404) come from
 * {@link SprintComparisonService}, so the export always returns exactly the rows of the comparison.
 * The CSV text is written by {@link SprintComparisonCsvWriter}; this class adds the encoding and the file name.
 */
@Service
@RequiredArgsConstructor
public class SprintComparisonExportServiceImpl implements SprintComparisonExportService {

    /** UTF-8 byte order mark: without it Excel reads the file in the local code page and breaks non-ASCII names. */
    static final String UTF8_BOM = "\uFEFF";
    static final String FILE_NAME_PREFIX = "sprint-comparison-project-";
    static final String FILE_EXTENSION = ".csv";

    private final SprintComparisonService sprintComparisonService;
    private final SprintComparisonCsvWriter csvWriter;

    /**
     * {@inheritDoc}
     *
     * <p>File name: {@code sprint-comparison-project-<projectId>[-from-<from>][-to-<to>].csv}, dates as ISO-8601,
     * e.g. {@code sprint-comparison-project-3-from-2026-11-01-to-2026-11-30.csv}.</p>
     */
    @Override
    public SprintComparisonCsvFile exportProjectSprints(Integer projectId, LocalDate from, LocalDate to) {
        List<SprintComparisonRowDTO> rows = sprintComparisonService.getProjectSprints(projectId, from, to);
        byte[] content = (UTF8_BOM + csvWriter.write(rows)).getBytes(StandardCharsets.UTF_8);
        return new SprintComparisonCsvFile(fileName(projectId, from, to), content);
    }

    static String fileName(Integer projectId, LocalDate from, LocalDate to) {
        StringBuilder name = new StringBuilder(FILE_NAME_PREFIX).append(projectId);
        if (from != null) {
            name.append("-from-").append(from);
        }
        if (to != null) {
            name.append("-to-").append(to);
        }
        return name.append(FILE_EXTENSION).toString();
    }
}
