package io.github.student.agile.resource.dto;

import java.time.Instant;

public record SprintReportDTO(Integer sprintID, String sprintName, Integer projectID,
                              Status status, Instant startedAt, Instant endedAt,
                              Integer initialIssueCount, Integer completedIssueCount,
                              Integer uncompletedIssueCount, Long velocity, Long uncompletedPoints,
                              String unit, boolean historyAvailable) {

    public enum Status {
        ACTIVE,
        COMPLETED
    }
}
