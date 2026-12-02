package io.github.student.agile.resource.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

/**
 * One sprint in the project sprint comparison. A null metric means it could not be reconstructed.
 */
@Schema(description = "Metrics for a sprint included in the project comparison")
public record SprintSummaryDTO(
        Integer sprintID,
        String sprintName,
        @Schema(description = "Lifecycle status of a started sprint")
        SprintReportDTO.Status status,
        @Schema(description = "Actual start time in UTC", nullable = true)
        Instant startedAt,
        @Schema(description = "Actual end time in UTC, null for an active sprint", nullable = true)
        Instant endedAt,
        @Schema(description = "Number of completed issues in the final or current scope", nullable = true)
        Integer completedIssueCount,
        @Schema(description = "Number of unfinished issues in the final or current scope", nullable = true)
        Integer uncompletedIssueCount,
        @Schema(description = "Story points completed within the final or current scope", nullable = true)
        Long velocity,
        @Schema(description = "Whether the initial commitment was recorded")
        boolean historyAvailable) {
}
