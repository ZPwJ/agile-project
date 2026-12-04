package io.github.student.agile.resource.analytics;

import java.time.LocalDate;

/**
 * CSV export of the project sprint comparison (WF-7).
 */
public interface SprintComparisonExportService {

    /**
     * Exports the same rows as {@link SprintComparisonService#getProjectSprints}, with the same filters and validation.
     *
     * @param projectId project identifier
     * @param from      start of the date range (inclusive) or {@code null} for no lower bound
     * @param to        end of the date range (inclusive) or {@code null} for no upper bound
     * @return CSV file; an empty comparison gives a file with the header row only
     */
    SprintComparisonCsvFile exportProjectSprints(Integer projectId, LocalDate from, LocalDate to);
}
