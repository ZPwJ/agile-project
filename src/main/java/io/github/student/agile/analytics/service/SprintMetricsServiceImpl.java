package io.github.student.agile.analytics.service;

import io.github.student.agile.analytics.domain.SprintEvent;
import io.github.student.agile.analytics.domain.SprintEventType;
import io.github.student.agile.analytics.dto.SprintState;
import io.github.student.agile.analytics.repository.SprintEventRepository;
import io.github.student.agile.analytics.repository.SprintIssueTotals;
import io.github.student.agile.analytics.repository.SprintIssueTotalsRepository;
import io.github.student.agile.resource.domain.Sprint;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;

/**
 * Rules: docs/analytics.md, sections 2.3, 2.4 and 3.1. Sprints with history are calculated from the event log,
 * the others from the issues currently assigned to them.
 */
@Service
@RequiredArgsConstructor
public class SprintMetricsServiceImpl implements SprintMetricsService {

    private final SprintEventRepository sprintEventRepository;
    private final SprintIssueTotalsRepository sprintIssueTotalsRepository;

    @Override
    public Map<Integer, SprintMetrics> calculate(Collection<Sprint> sprints) {
        if (sprints.isEmpty()) {
            return Map.of();
        }

        Map<Integer, List<SprintEvent>> eventsBySprint = sprintEventRepository
                .findAllBySprintIdInOrderByOccurredAtAscIdAsc(sprints.stream().map(Sprint::getId).toList())
                .stream()
                .collect(Collectors.groupingBy(SprintEvent::getSprintId));

        Map<Integer, SprintMetrics> metrics = new HashMap<>();
        List<Sprint> withoutHistory = new ArrayList<>();

        for (Sprint sprint : sprints) {
            List<SprintEvent> events = eventsBySprint.getOrDefault(sprint.getId(), List.of());
            if (hasHistory(sprint, events)) {
                metrics.put(sprint.getId(), fromEvents(sprint, events));
            } else {
                withoutHistory.add(sprint);
            }
        }

        metrics.putAll(fromCurrentIssues(withoutHistory));
        return metrics;
    }

    /**
     * A log without the initial scope (sprint started before the log existed) is not used at all.
     */
    private boolean hasHistory(Sprint sprint, List<SprintEvent> events) {
        if (SprintState.of(sprint) == SprintState.PLANNED || sprint.getStartDate() == null) {
            return false;
        }
        Instant start = sprint.getStartDate().toInstant();
        return events.stream().anyMatch(event -> isInitialScope(event, start));
    }

    private boolean isInitialScope(SprintEvent event, Instant sprintStart) {
        return event.getType() == SprintEventType.ADDED && event.getOccurredAt().equals(sprintStart);
    }

    /**
     * Replays the chronologically ordered log. The estimation of an issue is the one from its latest event.
     */
    private SprintMetrics fromEvents(Sprint sprint, List<SprintEvent> events) {
        Instant start = sprint.getStartDate().toInstant();
        Instant end = SprintState.of(sprint) == SprintState.FINISHED && sprint.getEndDate() != null
                ? sprint.getEndDate().toInstant()
                : null;

        Set<Integer> initialScope = new HashSet<>();
        Map<Integer, ScopeItem> scope = new HashMap<>();

        for (SprintEvent event : events) {
            if (end != null && event.getOccurredAt().isAfter(end)) {
                break;
            }
            if (isInitialScope(event, start)) {
                initialScope.add(event.getIssueId());
            }
            int points = points(event.getEstimation());
            switch (event.getType()) {
                case ADDED -> scope.put(event.getIssueId(), new ScopeItem(points, false));
                case REMOVED -> scope.remove(event.getIssueId());
                case COMPLETED -> scope.computeIfPresent(event.getIssueId(),
                        (id, item) -> new ScopeItem(points, true));
                case ESTIMATION_CHANGED, STATUS_CHANGED -> scope.computeIfPresent(event.getIssueId(),
                        (id, item) -> new ScopeItem(points, item.completed()));
            }
        }

        int completedCount = 0;
        int velocity = 0;
        int incompletePoints = 0;
        for (ScopeItem item : scope.values()) {
            if (item.completed()) {
                completedCount++;
                velocity += item.points();
            } else {
                incompletePoints += item.points();
            }
        }

        return new SprintMetrics(true, initialScope.size(), completedCount, scope.size() - completedCount,
                velocity, incompletePoints);
    }

    private Map<Integer, SprintMetrics> fromCurrentIssues(List<Sprint> sprints) {
        if (sprints.isEmpty()) {
            return Map.of();
        }

        Map<Integer, SprintIssueTotals> totalsBySprint = sprintIssueTotalsRepository
                .findTotalsBySprintIds(sprints.stream().map(Sprint::getId).toList(), DONE.getStatusID())
                .stream()
                .collect(Collectors.toMap(SprintIssueTotals::getSprintId, Function.identity()));

        return sprints.stream().collect(Collectors.toMap(
                Sprint::getId,
                sprint -> fromTotals(sprint, totalsBySprint.get(sprint.getId()))));
    }

    private SprintMetrics fromTotals(Sprint sprint, SprintIssueTotals totals) {
        int issueCount = totals == null ? 0 : totals.getIssueCount().intValue();
        int completedCount = totals == null ? 0 : totals.getCompletedCount().intValue();
        int totalPoints = totals == null ? 0 : totals.getTotalPoints().intValue();
        int velocity = totals == null ? 0 : totals.getCompletedPoints().intValue();

        // Closing a sprint moves unfinished issues back to the backlog, so they cannot be counted any more.
        if (SprintState.of(sprint) == SprintState.FINISHED) {
            return new SprintMetrics(false, null, completedCount, null, velocity, null);
        }

        return new SprintMetrics(false, null, completedCount, issueCount - completedCount,
                velocity, totalPoints - velocity);
    }

    private int points(Integer estimation) {
        return estimation == null ? 0 : Math.max(estimation, 0);
    }

    private record ScopeItem(int points, boolean completed) {
    }
}
