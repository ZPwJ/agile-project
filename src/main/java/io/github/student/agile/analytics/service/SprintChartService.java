package io.github.student.agile.analytics.service;

import io.github.student.agile.analytics.dto.BurndownDTO;
import io.github.student.agile.analytics.dto.BurnupDTO;

public interface SprintChartService {

    BurndownDTO getBurndown(Integer sprintId);

    BurnupDTO getBurnup(Integer sprintId);
}
