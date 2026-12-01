package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.dto.SprintReportDTO;

public interface SprintAnalyticsService {
    SprintReportDTO getSprintReport(Integer sprintId);

    boolean isDone(Issue issue);
}
