package io.github.student.agile.resource.domain;

public record SprintMetrics(
        int completedIssues,
        int uncompletedIssues,
        int totalStoryPoints,
        int velocity,
        int uncompletedStoryPoints) {
}
