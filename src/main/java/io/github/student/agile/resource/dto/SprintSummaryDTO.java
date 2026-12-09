package io.github.student.agile.resource.dto;

import java.time.ZonedDateTime;

public record SprintSummaryDTO(
        Integer id,
        String name,
        ZonedDateTime startDate,
        ZonedDateTime startedAt,
        ZonedDateTime endedAt,
        int completedIssues,
        int uncompletedIssues,
        int velocity) {
}
