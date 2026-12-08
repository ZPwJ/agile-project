package io.github.student.agile.resource.service;

import io.github.student.agile.resource.dto.BurndownChartDTO;
import io.github.student.agile.resource.dto.BurnupChartDTO;

public interface SprintChartService {

    BurndownChartDTO getBurndownChart(Integer sprintId);
    BurnupChartDTO getBurnupChart(Integer sprintId);
}
