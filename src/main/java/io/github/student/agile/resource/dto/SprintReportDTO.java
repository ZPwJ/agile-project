package io.github.student.agile.resource.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "Sprint totals reconstructed from recorded events")
public record SprintReportDTO(
        Integer sprintID,
        String sprintName,
        Integer projectID,
        @Schema(description = "Lifecycle status of a started sprint")
        Status status,
        @Schema(description = "Actual start time in UTC", nullable = true)
        Instant startedAt,
        @Schema(description = "Actual end time in UTC, null for an active sprint", nullable = true)
        Instant endedAt,
        @Schema(description = "Number of issues committed at the start", nullable = true)
        Integer initialIssueCount,
        @Schema(description = "Number of completed issues in the final or current scope", nullable = true)
        Integer completedIssueCount,
        @Schema(description = "Number of unfinished issues in the final or current scope", nullable = true)
        Integer uncompletedIssueCount,
        @Schema(description = "Story points completed within the final or current scope", nullable = true)
        Long velocity,
        @Schema(description = "Story points remaining within the final or current scope", nullable = true)
        Long uncompletedPoints,
        @Schema(description = "Unit of work", example = "STORY_POINTS")
        String unit,
        @Schema(description = "Whether the initial commitment was recorded")
        boolean historyAvailable) {

    public enum Status {
        ACTIVE,
        COMPLETED
    }
}
