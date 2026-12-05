package io.github.student.agile.resource.service;

import io.github.student.agile.resource.dto.SprintReportDTO;

public interface ReportService {
    SprintReportDTO generateReport(Integer sprintId);
}
