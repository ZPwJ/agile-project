package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.SprintMetrics;
import io.github.student.agile.resource.dto.SprintReportDTO;

import java.util.Collection;

public interface SprintMetricsService {

    SprintMetrics calculate(Collection<Issue> issues);
    SprintReportDTO getSprintReport(Integer sprintID);
}
