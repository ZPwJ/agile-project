package io.github.student.agile.resource.analytics;

import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Calculates chart points by replaying the sprint history up to each point.
 *
 * <p>Points are taken at the sprint start, every UTC midnight during the sprint and the sprint end
 * (now for an ongoing sprint). {@code remainingWork = totalScope - completedWork}, so scope and estimation
 * changes are included and a fully completed sprint ends at 0. A completed issue keeps its estimation
 * from the {@code COMPLETED} event, the same as velocity in {@link SprintMetricsCalculatorImpl}.</p>
 */
@Component
@RequiredArgsConstructor
public class SprintChartCalculatorImpl implements SprintChartCalculator {

    private final Clock clock;

    @Override
    public List<SprintChartPoint> calculatePoints(Sprint sprint, List<SprintIssueEvent> events) {
        List<SprintIssueEvent> sprintEvents = events == null ? List.of() : events;
        SprintHistory.requireEventsOfSprint(sprint, sprintEvents);

        if (sprint.getStartedAt() == null || !SprintHistory.isStartRecorded(sprintEvents)) {
            return List.of();
        }

        Map<Integer, IssueState> issues = new HashMap<>();
        List<SprintChartPoint> points = new ArrayList<>();
        int next = 0;
        for (ZonedDateTime moment : moments(sprint)) {
            while (next < sprintEvents.size()
                    && !sprintEvents.get(next).getOccurredAt().toInstant().isAfter(moment.toInstant())) {
                apply(issues, sprintEvents.get(next++));
            }
            points.add(toPoint(moment, issues.values()));
        }
        return points;
    }

    /** Sprint start, every UTC midnight after it and before the end, and the end if it is after the start. */
    private List<ZonedDateTime> moments(Sprint sprint) {
        ZonedDateTime start = sprint.getStartedAt().withZoneSameInstant(ZoneOffset.UTC);
        ZonedDateTime end = sprint.getEndDate() != null
                ? sprint.getEndDate().withZoneSameInstant(ZoneOffset.UTC)
                : ZonedDateTime.now(clock);

        List<ZonedDateTime> moments = new ArrayList<>();
        moments.add(start);
        for (ZonedDateTime midnight = start.toLocalDate().plusDays(1).atStartOfDay(ZoneOffset.UTC);
             midnight.isBefore(end);
             midnight = midnight.plusDays(1)) {
            moments.add(midnight);
        }
        if (end.isAfter(start)) {
            moments.add(end);
        }
        return moments;
    }

    /** Estimation changes of a completed issue are ignored (see {@link SprintMetricsCalculatorImpl}). */
    private static void apply(Map<Integer, IssueState> issues, SprintIssueEvent event) {
        IssueState issue = issues.computeIfAbsent(event.getIssueId(), id -> new IssueState());
        int estimation = SprintHistory.points(event.getEstimation());
        switch (event.getEventType()) {
            case SCOPE_AT_START, ADDED -> {
                issue.inScope = true;
                if (!issue.completed) {
                    issue.estimation = estimation;
                }
            }
            case REMOVED -> issue.inScope = false;
            case ESTIMATION_CHANGED -> {
                if (!issue.completed) {
                    issue.estimation = estimation;
                }
            }
            case COMPLETED -> {
                issue.completed = true;
                issue.estimation = estimation;
            }
        }
    }

    private static SprintChartPoint toPoint(ZonedDateTime moment, Collection<IssueState> issues) {
        int totalScope = 0;
        int completedWork = 0;
        for (IssueState issue : issues) {
            if (issue.inScope) {
                totalScope += issue.estimation;
                if (issue.completed) {
                    completedWork += issue.estimation;
                }
            }
        }
        return SprintChartPoint.builder()
                .timestamp(moment)
                .remainingWork(totalScope - completedWork)
                .completedWork(completedWork)
                .totalScope(totalScope)
                .build();
    }

    /** State of one issue at the current moment of the replay. */
    private static final class IssueState {
        private int estimation;
        private boolean inScope;
        private boolean completed;
    }
}
