package io.github.student.agile.resource.analytics;

import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.dto.analytics.SprintMetrics;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.SCOPE_AT_START;

/**
 * Calculates sprint metrics from the sprint event history or, when the start of the sprint was not recorded,
 * from the current issues.
 *
 * <p>An issue is completed when its status is {@code DONE}. An issue without an estimation counts towards
 * the issue counts but adds 0 points.</p>
 */
@Component
public class SprintMetricsCalculatorImpl implements SprintMetricsCalculator {

    @Override
    public SprintMetrics calculate(Sprint sprint, List<Issue> issues, List<SprintIssueEvent> events) {
        List<SprintIssueEvent> sprintEvents = events == null ? List.of() : events;
        requireEventsOfSprint(sprint, sprintEvents);

        if (!isStartRecorded(sprintEvents)) {
            return calculateFromCurrentIssues(issues == null ? List.of() : issues);
        }
        return calculateFromHistory(sprintEvents);
    }

    /**
     * Events of another sprint mean a bug in the caller (e.g. events of many sprints loaded in one query
     * and not grouped), so they are rejected instead of being silently mixed into the metrics.
     */
    private static void requireEventsOfSprint(Sprint sprint, List<SprintIssueEvent> events) {
        for (SprintIssueEvent event : events) {
            if (event.getSprint() == null || !Objects.equals(event.getSprint().getId(), sprint.getId())) {
                throw new IllegalArgumentException(
                        "Event " + event.getId() + " does not belong to sprint " + sprint.getId());
            }
        }
    }

    /**
     * The history is complete only when the start of the sprint was recorded. A sprint cannot be started
     * without issues, so a recorded start always has at least one {@code SCOPE_AT_START} event. Events without it
     * come from a sprint that was already active when the events started to be recorded.
     */
    private static boolean isStartRecorded(List<SprintIssueEvent> events) {
        return events.stream().anyMatch(event -> event.getEventType() == SCOPE_AT_START);
    }

    /**
     * Sprint with history. Events are replayed in chronological order:
     * <ul>
     *     <li>scope = {@code SCOPE_AT_START} + {@code ADDED} − {@code REMOVED},</li>
     *     <li>completed = issues with a {@code COMPLETED} event that are still in scope,</li>
     *     <li>velocity uses the estimation at the moment of completion, so later estimation changes are ignored,</li>
     *     <li>uncompleted estimation uses the last known estimation of each uncompleted issue.</li>
     * </ul>
     * The current issues are not used: they are unassigned when the sprint stops.
     */
    private static SprintMetrics calculateFromHistory(List<SprintIssueEvent> events) {
        Set<Integer> initialScope = new HashSet<>();
        Set<Integer> scope = new HashSet<>();
        Map<Integer, Integer> lastEstimation = new HashMap<>();
        Map<Integer, Integer> completionEstimation = new HashMap<>();

        for (SprintIssueEvent event : events) {
            Integer issueId = event.getIssueId();
            switch (event.getEventType()) {
                case SCOPE_AT_START -> {
                    initialScope.add(issueId);
                    scope.add(issueId);
                    lastEstimation.put(issueId, event.getEstimation());
                }
                case ADDED -> {
                    scope.add(issueId);
                    lastEstimation.put(issueId, event.getEstimation());
                }
                case REMOVED -> scope.remove(issueId);
                case ESTIMATION_CHANGED -> lastEstimation.put(issueId, event.getEstimation());
                case COMPLETED -> completionEstimation.put(issueId, event.getEstimation());
            }
        }

        int completedIssueCount = 0;
        int uncompletedIssueCount = 0;
        int velocity = 0;
        int uncompletedEstimation = 0;
        for (Integer issueId : scope) {
            if (completionEstimation.containsKey(issueId)) {
                completedIssueCount++;
                velocity += points(completionEstimation.get(issueId));
            } else {
                uncompletedIssueCount++;
                uncompletedEstimation += points(lastEstimation.get(issueId));
            }
        }

        return SprintMetrics.builder()
                .historyAvailable(true)
                .initialIssueCount(initialScope.size())
                .completedIssueCount(completedIssueCount)
                .uncompletedIssueCount(uncompletedIssueCount)
                .velocity(velocity)
                .uncompletedEstimation(uncompletedEstimation)
                .build();
    }

    /**
     * Sprint without history (not started yet or started before events were recorded, even if it has later events):
     * only the issues currently assigned to the sprint and their current estimations are known,
     * so the initial issue count is unknown.
     */
    private static SprintMetrics calculateFromCurrentIssues(List<Issue> issues) {
        int completedIssueCount = 0;
        int uncompletedIssueCount = 0;
        int velocity = 0;
        int uncompletedEstimation = 0;
        for (Issue issue : issues) {
            if (isDone(issue)) {
                completedIssueCount++;
                velocity += points(issue.getEstimation());
            } else {
                uncompletedIssueCount++;
                uncompletedEstimation += points(issue.getEstimation());
            }
        }

        return SprintMetrics.builder()
                .historyAvailable(false)
                .initialIssueCount(null)
                .completedIssueCount(completedIssueCount)
                .uncompletedIssueCount(uncompletedIssueCount)
                .velocity(velocity)
                .uncompletedEstimation(uncompletedEstimation)
                .build();
    }

    private static boolean isDone(Issue issue) {
        return issue.getIssueStatus() != null && DONE.getStatusID().equals(issue.getIssueStatus().getId());
    }

    /** An issue without an estimation adds 0 points. */
    private static int points(Integer estimation) {
        return estimation == null ? 0 : estimation;
    }
}
