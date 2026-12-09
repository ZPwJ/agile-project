package io.github.student.agile.resource.service;

import io.github.student.agile.resource.dto.SingleSprintReportDTO;

public interface SingleReportService {
    SingleSprintReportDTO generateReport(Integer sprintId);
}
