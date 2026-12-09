package io.github.student.agile.resource.domain;

import java.util.List;

public record SprintChart(Integer sprintId, boolean isHistoryAvailable, List<SprintChartPoint> points) {
}
