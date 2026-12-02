package io.github.student.agile.resource.analytics;

/**
 * Status and estimation of an issue currently assigned to a sprint, together with the sprint id.
 * Lets the state of the issues of many sprints be loaded with a single projection query
 * ({@code IssueRepository.findStatesBySprintIdIn}) and grouped by sprint in memory.
 *
 * @param sprintId   sprint the issue is assigned to
 * @param statusId   id of the issue status, {@code null} when the issue has no status
 * @param estimation estimation in story points, {@code null} when the issue has no estimation
 */
public record SprintIssueStateRow(Integer sprintId, Integer statusId, Integer estimation) {

    /** The state without the sprint id, as expected by {@link SprintMetricsCalculator}. */
    public SprintIssueState toState() {
        return new SprintIssueState(statusId, estimation);
    }
}
