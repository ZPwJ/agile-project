package io.github.student.agile.resource.dto.analytics;

import java.util.List;

public record BurndownChartDTO(
        Integer sprintId,
        String sprintName,
        String unit,
        int initialScope,
        List<BurndownPointDTO> points
) {}