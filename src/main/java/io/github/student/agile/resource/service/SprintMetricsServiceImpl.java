package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class SprintMetricsServiceImpl implements SprintMetricsService {

    private static final Comparator<SprintIssueEvent> EVENT_ORDER =
            Comparator.comparing(SprintIssueEvent::getOccurredAt).thenComparing(SprintIssueEvent::getId);

    private final SprintEventReader eventReader;

    @Override
    public SprintMetrics calculate(Sprint sprint) {
        return calculate(sprint, eventReader.findBySprintIDs(List.of(sprint.getId())));
    }

    @Override
    public SprintMetrics calculate(Sprint sprint, List<SprintIssueEvent> events) {
        Instant endedAt = sprint.getEndedAt();
        return calculate(events.stream()
                .filter(event -> sprint.getId().equals(event.getSprintID()))
                .filter(event -> endedAt == null || !event.getOccurredAt().isAfter(endedAt))
                .toList());
    }

    @Override
    public SprintMetrics calculate(List<SprintIssueEvent> events) {
        validateSprintEvents(events);

        Replay replay = new Replay();
        events.stream().sorted(EVENT_ORDER).forEach(replay::apply);
        return replay.metrics();
    }

    @Override
    public List<SprintMetrics> calculateAt(List<SprintIssueEvent> events, List<Instant> cutoffs) {
        validateSprintEvents(events);
        List<SprintIssueEvent> ordered = events.stream().sorted(EVENT_ORDER).toList();
        List<SprintMetrics> snapshots = new ArrayList<>(cutoffs.size());
        Replay replay = new Replay();
        SprintMetrics previous = replay.metrics();
        int eventIndex = 0;
        for (Instant cutoff : cutoffs) {
            int firstNewEvent = eventIndex;
            while (eventIndex < ordered.size() && !ordered.get(eventIndex).getOccurredAt().isAfter(cutoff)) {
                replay.apply(ordered.get(eventIndex++));
            }
            if (eventIndex != firstNewEvent) {
                previous = replay.metrics();
            }
            snapshots.add(previous);
        }
        return snapshots;
    }

    private void validateSprintEvents(List<SprintIssueEvent> events) {
        if (!events.isEmpty()) {
            Integer sprintID = events.getFirst().getSprintID();
            if (events.stream().anyMatch(event -> !sprintID.equals(event.getSprintID()))) {
                throw new IllegalArgumentException("Events must belong to one sprint");
            }
        }
    }

    @Override
    public SprintMetrics calculate(boolean reportingScopeReliable, Integer initialIssueCount,
                                   Map<Integer, Integer> estimationsInScope, Set<Integer> completedIssueIDs) {
        if (!reportingScopeReliable) {
            return new SprintMetrics(initialIssueCount, null, null, null, null);
        }

        int completedIssueCount = 0;
        long velocity = 0;
        long uncompletedPoints = 0;
        for (Map.Entry<Integer, Integer> issue : estimationsInScope.entrySet()) {
            Integer estimation = issue.getValue();
            long points = estimation == null ? 0 : Math.max(0, estimation);
            if (completedIssueIDs.contains(issue.getKey())) {
                completedIssueCount++;
                velocity += points;
            } else {
                uncompletedPoints += points;
            }
        }

        int uncompletedIssueCount = estimationsInScope.size() - completedIssueCount;
        return new SprintMetrics(initialIssueCount, completedIssueCount, uncompletedIssueCount,
                velocity, uncompletedPoints);
    }

    private class Replay {

        private final Set<Integer> initialIssues = new HashSet<>();
        private final Map<Integer, Integer> estimationsInScope = new HashMap<>();
        private final Set<Integer> completedIssues = new HashSet<>();
        private boolean consistent = true;

        void apply(SprintIssueEvent event) {
            Integer issueID = event.getIssueID();
            switch (event.getType()) {
                case COMMITTED -> {
                    consistent &= initialIssues.add(issueID);
                    consistent &= !estimationsInScope.containsKey(issueID);
                    estimationsInScope.put(issueID, event.getEstimation());
                }
                case ADDED -> {
                    consistent &= !estimationsInScope.containsKey(issueID);
                    estimationsInScope.put(issueID, event.getEstimation());
                }
                case REMOVED -> {
                    consistent &= estimationsInScope.containsKey(issueID);
                    estimationsInScope.remove(issueID);
                    completedIssues.remove(issueID);
                }
                case COMPLETED -> {
                    consistent &= estimationsInScope.containsKey(issueID);
                    consistent &= completedIssues.add(issueID);
                }
            }
        }

        SprintMetrics metrics() {
            Integer initialCount = initialIssues.isEmpty() ? null : initialIssues.size();
            return calculate(consistent && initialCount != null, initialCount, estimationsInScope, completedIssues);
        }
    }
}
