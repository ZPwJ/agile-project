package io.github.student.agile.resource.analytics;

import io.github.student.agile.resource.dto.analytics.SprintReportDTO;

/**
 * Summary report of a single sprint (WF-1).
 */
public interface SprintReportService {

    /**
     * @param sprintId sprint identifier
     * @return summary report of the given sprint only
     * @throws io.github.student.agile.exception.definition.ResourceNotFoundException when the sprint does not exist
     */
    SprintReportDTO getSprintReport(Integer sprintId);
}
