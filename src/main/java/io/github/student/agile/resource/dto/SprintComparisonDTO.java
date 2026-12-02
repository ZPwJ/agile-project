package io.github.student.agile.resource.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * Started sprints of one project, ordered by actual start time and then by sprint identifier.
 */
@Schema(description = "Project sprint comparison")
public record SprintComparisonDTO(
        Integer projectID,
        @Schema(description = "Unit of work", example = "STORY_POINTS")
        String unit,
        @Schema(description = "Started sprints sorted by actual start time, then by sprint ID. Missing start times sort last")
        List<SprintSummaryDTO> sprints) {
}
