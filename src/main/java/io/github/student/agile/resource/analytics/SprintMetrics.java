package io.github.student.agile.resource.analytics;

import lombok.Builder;

/**
 * Sprint metrics; internal result of {@link SprintMetricsCalculator}.
 * Estimations are expressed in story points; an issue without an estimation counts towards issue counts
 * but adds 0 points.
 *
 * @param historyAvailable      {@code false} when the sprint has no recorded event history; the metrics are then
 *                              calculated from the issues currently assigned to the sprint
 * @param initialIssueCount     number of issues in the sprint scope when it started;
 *                              {@code null} when the sprint has no recorded history
 * @param completedIssueCount   number of completed issues (status DONE)
 * @param uncompletedIssueCount number of uncompleted issues
 * @param velocity              sum of estimations of completed issues
 * @param uncompletedEstimation sum of estimations of uncompleted issues
 */
@Builder
public record SprintMetrics(
        boolean historyAvailable,
        Integer initialIssueCount,
        int completedIssueCount,
        int uncompletedIssueCount,
        int velocity,
        int uncompletedEstimation
) {
}
