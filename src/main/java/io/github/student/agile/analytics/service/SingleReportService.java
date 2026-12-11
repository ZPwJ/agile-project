package io.github.student.agile.analytics.service;

import io.github.student.agile.analytics.dto.SingleSprintReportDTO;

public interface SingleReportService {
    SingleSprintReportDTO generateReport(Integer sprintId);
}
