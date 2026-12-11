package io.github.student.agile.resource.dto.analytics;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

public record BurnupChartDTO(
        Integer sprintId,
        String sprintName,
        @Schema(
                description = "Jednostka wszystkich wartości pracy na wykresie.",
                example = "STORY_POINTS"
        )
        String unit,
        List<BurnupPointDTO> points
) {
}