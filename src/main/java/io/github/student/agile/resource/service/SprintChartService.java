package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMMITTED;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SprintChartService {

    private final SprintReportAccess sprintReportAccess;
    private final SprintEventReader eventReader;
    private final SprintMetricsService metricsService;
    private final Clock clock;

    public List<Point> getPoints(Integer sprintID) {
        // Capture the active cutoff before reading a sprint that may be stopped concurrently.
        Instant asOf = clock.instant();
        Sprint sprint = sprintReportAccess.requireStartedSprint(sprintID);
        Instant start = sprint.getStartedAt();
        Instant end = Boolean.TRUE.equals(sprint.getIsDone()) ? sprint.getEndedAt() : asOf;
        if (start == null || end == null || end.isBefore(start)) {
            return List.of();
        }

        List<SprintIssueEvent> events = eventReader.findBySprintIDs(List.of(sprintID)).stream()
                .filter(event -> !event.getOccurredAt().isBefore(start) && !event.getOccurredAt().isAfter(end))
                .toList();
        boolean lateCommitment = events.stream()
                .anyMatch(event -> event.getType() == COMMITTED && event.getOccurredAt().isAfter(start));
        if (lateCommitment) {
            return List.of();
        }

        List<SprintIssueEvent> opening = events.stream()
                .filter(event -> event.getType() == COMMITTED)
                .toList();
        SprintMetrics initial = metricsService.calculate(opening);
        if (initial.uncompletedPoints() == null) {
            return List.of();
        }

        List<Instant> cutoffs = dailyCutoffs(start, end);
        List<SprintMetrics> snapshots = metricsService.calculateAt(events, cutoffs);
        List<Point> points = new ArrayList<>(cutoffs.size() + 1);
        points.add(new Point(start, initial));
        for (int index = 0; index < cutoffs.size(); index++) {
            SprintMetrics snapshot = snapshots.get(index);
            if (snapshot.uncompletedPoints() == null) {
                // The missing scope entry may predate every point calculated so far.
                return List.of();
            }
            points.add(new Point(cutoffs.get(index), snapshot));
        }
        return List.copyOf(points);
    }

    private List<Instant> dailyCutoffs(Instant start, Instant end) {
        List<Instant> cutoffs = new ArrayList<>();
        Instant dayEnd = start.truncatedTo(ChronoUnit.DAYS).plus(1, ChronoUnit.DAYS).minusNanos(1);
        while (dayEnd.isBefore(end)) {
            cutoffs.add(dayEnd);
            dayEnd = dayEnd.plus(1, ChronoUnit.DAYS);
        }
        cutoffs.add(end);
        return cutoffs;
    }

    public record Point(Instant timestamp, SprintMetrics metrics) {
    }
}
