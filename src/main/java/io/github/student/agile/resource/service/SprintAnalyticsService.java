package io.github.student.agile.resource.service;

import io.github.student.agile.resource.dto.BurndownDTO;
import io.github.student.agile.resource.dto.BurnupDTO;
import io.github.student.agile.resource.dto.SprintComparisonDTO;
import io.github.student.agile.resource.dto.SprintReportDTO;

import java.time.LocalDate;

public interface SprintAnalyticsService {
    SprintReportDTO getSprintReport(Integer sprintId);

    BurndownDTO getSprintBurndown(Integer sprintId);

    BurnupDTO getSprintBurnup(Integer sprintId);

    SprintComparisonDTO compareProjectSprints(Integer projectId, LocalDate from, LocalDate to);

    String exportSprintReportCsv(Integer sprintId);

    String exportProjectSprintsComparisonCsv(Integer projectId, LocalDate from, LocalDate to);
}