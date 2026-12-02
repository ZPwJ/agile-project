package io.github.student.agile.resource.dto;

import io.github.student.agile.resource.domain.dictionary.ChartUnit;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

public record BurndownChartDTO(
        Integer sprintId,
        @Schema(description = "Unit of all values in points.")
        ChartUnit unit,
        @Schema(description = "False when the sprint has no recorded issue events (e.g. it was started before the event log existed). Points are then not a reconstruction of the real history.")
        boolean historyAvailable,
        @Schema(description = "One point per sprint day, ordered chronologically from the actual start day to the actual end day (or today for an active sprint). Empty for a sprint that was not started.")
        List<BurndownPointDTO> points) {
}
