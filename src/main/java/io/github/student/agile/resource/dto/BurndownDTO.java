package io.github.student.agile.resource.dto;

import java.time.ZonedDateTime;
import java.util.List;

public record BurndownDTO(Integer sprintId, String unit, boolean historyAvailable, List<Point> points) {
    public record Point(ZonedDateTime timestamp, Long remaining) {
    }
}