package io.github.student.agile.analytics.service;

import io.github.student.agile.analytics.dto.SprintReportDTO;

import java.time.LocalDate;
import java.util.List;

public interface ReportService {

    List<SprintReportDTO> getSprintReports(
            Integer projectId,
            LocalDate from,
            LocalDate to
    );
}