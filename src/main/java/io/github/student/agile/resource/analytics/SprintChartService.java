package io.github.student.agile.resource.analytics;

import io.github.student.agile.resource.dto.analytics.BurnupPointDTO;
import io.github.student.agile.resource.dto.analytics.SprintChartDTO;

/**
 * Burndown and burnup chart data of a single sprint (WF-3, WF-4).
 */
public interface SprintChartService {

    /**
     * @param sprintId sprint identifier
     * @return burnup points of the given sprint only, in chronological order
     * @throws io.github.student.agile.exception.definition.ResourceNotFoundException when the sprint does not exist
     */
    SprintChartDTO<BurnupPointDTO> getBurnup(Integer sprintId);
}
