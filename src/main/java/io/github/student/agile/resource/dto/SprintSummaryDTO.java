package io.github.student.agile.resource.dto;

import java.time.Instant;

/**
 * One sprint in the project sprint comparison. A null metric means it could not be reconstructed.
 */
public record SprintSummaryDTO(Integer sprintID, String sprintName, SprintReportDTO.Status status,
                               Instant startedAt, Instant endedAt, Integer completedIssueCount,
                               Integer uncompletedIssueCount, Long velocity, boolean historyAvailable) {
}
