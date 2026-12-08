package io.github.student.agile.resource.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.ZonedDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BurnupDTO {
    @Schema(description = "Identifier of the requested sprint")
    private Integer sprintId;

    @Schema(description = "Unit used for completed and totalScope values", example = "estimationPoints")
    private String unit;

    @Schema(description = "Whether this sprint has recorded completion history")
    private boolean historyAvailable;

    @Schema(description = "Scope is the fixed snapshot taken when the sprint started; later scope changes are not recorded",
            example = "snapshotAtSprintStart")
    private String scopePolicy;

    @Schema(description = "Burnup points ordered by timestamp and then by recorded point id")
    private List<Point> points;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Point {
        @Schema(description = "Time when this progress point was recorded")
        private ZonedDateTime timestamp;

        @Schema(description = "Cumulative estimated work completed by timestamp, in the unit declared by the response")
        private Long completed;

        @Schema(description = "Total estimated work in the sprint-start scope snapshot, in the unit declared by the response")
        private Long totalScope;
    }
}
