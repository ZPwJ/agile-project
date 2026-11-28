package io.github.student.agile.resource.service;

/**
 * Metrics for one sprint. A null value means the metric could not be reconstructed.
 */
public record SprintMetrics(Integer initialIssueCount, Integer completedIssueCount,
                            Integer uncompletedIssueCount, Long velocity, Long uncompletedPoints) {
}
