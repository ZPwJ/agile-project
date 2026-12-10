package io.github.student.agile.analytics.service;

import io.github.student.agile.analytics.dto.SprintReportDTO;

public interface SprintReportService {

    SprintReportDTO getReport(Integer sprintId);
}
