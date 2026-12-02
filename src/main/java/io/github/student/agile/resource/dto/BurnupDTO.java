package io.github.student.agile.resource.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Completed and total work over the sprint")
public record BurnupDTO(
        Integer sprintID,
        @Schema(description = "Unit of work", example = "STORY_POINTS")
        String unit,
        @Schema(description = "Whether the event history supports reconstructing the series")
        boolean historyAvailable,
        @Schema(description = "Chronological snapshots, empty when history is unavailable")
        List<BurnupPointDTO> points) {
}
