package io.github.student.agile.resource.dto;

import java.time.ZonedDateTime;

public record SprintReportDTO(
        Integer sprintId,
        String sprintName,
        Integer projectId,
        ZonedDateTime startedAt,
        ZonedDateTime endedAt,
        Integer initialIssues,
        int completedIssues,
        int uncompletedIssues,
        int totalStoryPoints,
        int velocity,
        int uncompletedStoryPoints) {
}
