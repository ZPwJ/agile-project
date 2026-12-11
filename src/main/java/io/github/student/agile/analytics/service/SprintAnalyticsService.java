package io.github.student.agile.analytics.service;
import io.github.student.agile.analytics.dto.BurnupChartDTO;
import io.github.student.agile.analytics.dto.BurndownChartDTO;

public interface SprintAnalyticsService {
    BurndownChartDTO getBurndownChart(Integer sprintId);
    BurnupChartDTO getBurnupChart(Integer sprintId);
}