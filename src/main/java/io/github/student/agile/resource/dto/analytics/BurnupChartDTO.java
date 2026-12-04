package io.github.student.agile.resource.dto.analytics;

import java.util.List;

public record BurnupChartDTO(
        Integer sprintId,
        String sprintName,
        String unit,
        List<BurnupPointDTO> points
) {
}