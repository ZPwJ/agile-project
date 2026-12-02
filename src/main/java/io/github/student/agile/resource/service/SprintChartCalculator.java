package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.SprintChartPoint;
import io.github.student.agile.resource.domain.SprintIssueEvent;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class SprintChartCalculator {

    private SprintChartCalculator() {
    }

    public static List<SprintChartPoint> calculateDailyPoints(List<SprintIssueEvent> events, LocalDate firstDay, LocalDate lastDay) {
        if (lastDay.isBefore(firstDay)) {
            return List.of();
        }
        List<SprintIssueEvent> chronologicalEvents = events.stream()
                .sorted(Comparator.comparing(SprintIssueEvent::getOccurredAt))
                .toList();
        return firstDay.datesUntil(lastDay.plusDays(1))
                .map(day -> pointAtEndOf(day, chronologicalEvents))
                .toList();
    }

    private static SprintChartPoint pointAtEndOf(LocalDate day, List<SprintIssueEvent> chronologicalEvents) {
        List<SprintIssueEvent> eventsUntilDay = chronologicalEvents.stream()
                .filter(event -> !dayOf(event).isAfter(day))
                .toList();
        Map<Integer, ScopedIssue> scope = replay(eventsUntilDay);
        return new SprintChartPoint(day, totalScopeOf(scope), completedOf(scope));
    }

    private static Map<Integer, ScopedIssue> replay(List<SprintIssueEvent> events) {
        Map<Integer, ScopedIssue> scope = new HashMap<>();
        for (SprintIssueEvent event : events) {
            apply(event, scope);
        }
        return scope;
    }

    private static void apply(SprintIssueEvent event, Map<Integer, ScopedIssue> scope) {
        switch (event.getType()) {
            case SCOPE_AT_START, ADDED -> scope.put(event.getIssueId(), new ScopedIssue(pointsOf(event), false));
            case REMOVED -> scope.remove(event.getIssueId());
            case COMPLETED -> scope.computeIfPresent(event.getIssueId(), (issueId, issue) -> issue.markCompleted());
        }
    }

    private static int totalScopeOf(Map<Integer, ScopedIssue> scope) {
        return scope.values().stream()
                .mapToInt(ScopedIssue::points)
                .sum();
    }

    private static int completedOf(Map<Integer, ScopedIssue> scope) {
        return scope.values().stream()
                .filter(ScopedIssue::isCompleted)
                .mapToInt(ScopedIssue::points)
                .sum();
    }

    private static LocalDate dayOf(SprintIssueEvent event) {
        return event.getOccurredAt().withZoneSameInstant(ZoneOffset.UTC).toLocalDate();
    }

    private static int pointsOf(SprintIssueEvent event) {
        return Objects.requireNonNullElse(event.getEstimation(), 0);
    }

    private record ScopedIssue(int points, boolean isCompleted) {

        ScopedIssue markCompleted() {
            return new ScopedIssue(points, true);
        }
    }
}
