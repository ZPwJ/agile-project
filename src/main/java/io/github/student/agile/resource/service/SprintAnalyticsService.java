package io.github.student.agile.resource.service;
import io.github.student.agile.resource.dto.analytics.BurnupChartDTO;
import io.github.student.agile.resource.dto.analytics.BurndownChartDTO;

public interface SprintAnalyticsService {
    BurndownChartDTO getBurndownChart(Integer sprintId);
    BurnupChartDTO getBurnupChart(Integer sprintId);
}