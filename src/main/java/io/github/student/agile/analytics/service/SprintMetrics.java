package io.github.student.agile.analytics.service;

/**
 * Metrics of a single sprint (docs/analytics.md, sections 2.4 and 3.1).
 * A {@code null} value means that it cannot be determined from the stored data.
 */
public record SprintMetrics(
        boolean historyAvailable,
        Integer initialIssueCount,
        Integer completedIssueCount,
        Integer incompleteIssueCount,
        Integer velocity,
        Integer incompletePoints) {
}
