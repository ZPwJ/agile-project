package io.github.student.agile.resource.service;

import io.github.student.agile.resource.dto.BurndownDTO;
import io.github.student.agile.resource.dto.BurnupDTO;
import io.github.student.agile.resource.dto.SprintReportDTO;

public interface SprintAnalyticsService {
    SprintReportDTO getSprintReport(Integer sprintId);

    BurndownDTO getSprintBurndown(Integer sprintId);

    BurnupDTO getSprintBurnup(Integer sprintId);
}