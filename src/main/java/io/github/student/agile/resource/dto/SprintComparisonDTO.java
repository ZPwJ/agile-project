package io.github.student.agile.resource.dto;

import java.util.List;

/**
 * Started sprints of one project, ordered by actual start time and then by sprint identifier.
 */
public record SprintComparisonDTO(Integer projectID, String unit, List<SprintSummaryDTO> sprints) {
}
