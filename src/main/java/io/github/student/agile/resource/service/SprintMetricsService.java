package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintMetrics;
import io.github.student.agile.resource.dto.SprintReportDTO;

import java.util.Collection;
import java.util.Map;

public interface SprintMetricsService {

    SprintMetrics calculate(Collection<Issue> issues);
    SprintMetrics calculate(Sprint sprint);
    Map<Integer, SprintMetrics> calculateAll(Collection<Sprint> sprints);
    SprintReportDTO getSprintReport(Integer sprintID);
}
