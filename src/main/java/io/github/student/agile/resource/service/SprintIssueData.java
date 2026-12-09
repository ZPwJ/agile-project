package io.github.student.agile.resource.service;

import java.time.ZonedDateTime;

public record SprintIssueData(
        Integer issueId,
        int estimation,
        boolean completed,
        ZonedDateTime completedAt
) {
}
