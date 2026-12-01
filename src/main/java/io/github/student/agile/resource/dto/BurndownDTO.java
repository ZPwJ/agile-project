package io.github.student.agile.resource.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.ZonedDateTime;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class BurndownDTO {
    private Integer sprintId;
    private String unit;
    private boolean historyAvailable;
    private List<Point> points;

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Point {
        private ZonedDateTime timestamp;
        private Long remaining;
    }
}