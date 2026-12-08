package io.github.student.agile.resource.analytics;

/**
 * Current state of an issue assigned to a sprint, loaded with a projection query instead of
 * {@code Issue} entities ({@code Issue.comments} is eager, so loading entities would run a query per issue).
 * Input of {@link SprintMetricsCalculator} for a sprint without history.
 *
 * @param statusId   identifier of the current status, {@code null} when the issue has no status
 * @param estimation current estimation in story points, {@code null} when not estimated
 */
public record SprintIssueState(Integer statusId, Integer estimation) {
}
