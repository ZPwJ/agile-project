package io.github.student.agile.analytics;


import java.time.LocalDate;

interface SprintAnalyticsService {
    SprintReportDTO getSprintReport(Integer sprintId);

    BurndownDTO getSprintBurndown(Integer sprintId);

    BurnupDTO getSprintBurnup(Integer sprintId);

    SprintComparisonDTO compareProjectSprints(Integer projectId, LocalDate from, LocalDate to);

    String exportSprintReportCsv(Integer sprintId);

    String exportProjectSprintsComparisonCsv(Integer projectId, LocalDate from, LocalDate to);
}