package io.github.student.agile.resource.service;

import io.github.student.agile.resource.dto.SprintReportDTO;

import java.time.LocalDate;
import java.util.List;

public interface ReportService {

    List<SprintReportDTO> getSprintReports(
            Integer projectId,
            LocalDate from,
            LocalDate to
    );
}
