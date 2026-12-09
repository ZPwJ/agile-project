package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintScopeEvent;
import io.github.student.agile.resource.domain.dictionary.SprintScopeEventType;
import io.github.student.agile.resource.dto.BurnupPointDTO;
import io.github.student.agile.resource.dto.SprintBurnupDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Burnup scope policy:
 * - total scope is the sum of estimations of issues currently in the scope: START and ADDED put an issue in the scope
 *   with the estimation recorded in the event, REMOVED takes the issue out with exactly the estimation that was added;
 * - estimations are frozen at event time for both scope and completed work, later estimation edits are not reconstructed;
 * - an issue counts as completed no earlier than the moment it entered the scope;
 * - without a START event of this sprint (no or partial history) the scope is constant and scopeHistoryAvailable is false.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class SprintBurnupServiceImpl implements SprintBurnupService {

    private static final String UNIT = "STORY_POINTS";

    private final SprintAnalyticsDataProvider sprintAnalyticsDataProvider;
    private final Clock clock;

    private record ScopeEntry(ZonedDateTime enteredAt, int estimation) {
    }

    @Override
    public SprintBurnupDTO getSprintBurnup(Integer sprintId) {

        SprintAnalyticsData data = onlyOwnScopeEvents(sprintAnalyticsDataProvider.getSprintAnalyticsData(sprintId));
        boolean scopeHistoryAvailable = hasStartEvent(data.scopeEvents());
        Map<Integer, ScopeEntry> scopeEntries = scopeHistoryAvailable
                ? scopeEntries(data.scopeEvents())
                : Map.of();
        List<ZonedDateTime> timeline = buildTimeline(data);
        ZonedDateTime sprintEnd = timeline.isEmpty() ? null : timeline.getLast();

        List<BurnupPointDTO> points = timeline.stream()
                .map(moment -> BurnupPointDTO.builder()
                        .timestamp(moment)
                        .completedWork(completedWorkAt(data.issues(), scopeEntries, moment, sprintEnd))
                        .totalScope(totalScopeAt(data, scopeHistoryAvailable, moment))
                        .build())
                .toList();

        return SprintBurnupDTO.builder()
                .sprintId(data.sprint().getId())
                .unit(UNIT)
                .scopeHistoryAvailable(scopeHistoryAvailable)
                .points(points)
                .build();
    }

    private SprintAnalyticsData onlyOwnScopeEvents(SprintAnalyticsData data) {

        Integer sprintId = data.sprint().getId();
        List<SprintScopeEvent> ownEvents = data.scopeEvents().stream()
                .filter(event -> sprintId.equals(event.getSprintId()))
                .toList();
        return new SprintAnalyticsData(data.sprint(), data.issues(), ownEvents);
    }

    private boolean hasStartEvent(List<SprintScopeEvent> events) {

        return events.stream().anyMatch(event -> event.getType() == SprintScopeEventType.START);
    }

    private List<ZonedDateTime> buildTimeline(SprintAnalyticsData data) {

        ZonedDateTime start = resolveStart(data);
        if (start == null) {
            return List.of();
        }
        start = start.withZoneSameInstant(ZoneOffset.UTC);
        ZonedDateTime end = resolveEnd(data.sprint(), start);

        List<ZonedDateTime> moments = new ArrayList<>();
        moments.add(start);

        ZonedDateTime midnight = start.toLocalDate().plusDays(1).atStartOfDay(ZoneOffset.UTC);
        while (midnight.isBefore(end)) {
            moments.add(midnight);
            midnight = midnight.plusDays(1);
        }
        if (end.isAfter(start)) {
            moments.add(end);
        }
        return moments;
    }

    private ZonedDateTime resolveStart(SprintAnalyticsData data) {

        return data.scopeEvents().stream()
                .filter(event -> event.getType() == SprintScopeEventType.START)
                .map(SprintScopeEvent::getOccurredAt)
                .min(ZonedDateTime::compareTo)
                .orElse(data.sprint().getStartDate());
    }

    private ZonedDateTime resolveEnd(Sprint sprint, ZonedDateTime start) {

        boolean finished = Boolean.TRUE.equals(sprint.getIsDone()) && sprint.getEndDate() != null;
        ZonedDateTime end = (finished ? sprint.getEndDate() : ZonedDateTime.now(clock))
                .withZoneSameInstant(ZoneOffset.UTC);
        return end.isBefore(start) ? start : end;
    }

    private Map<Integer, ScopeEntry> scopeEntries(List<SprintScopeEvent> events) {

        Map<Integer, ScopeEntry> entries = new HashMap<>();
        events.stream()
                .filter(event -> event.getType() != SprintScopeEventType.REMOVED)
                .forEach(event -> entries.merge(event.getIssueId(),
                        new ScopeEntry(event.getOccurredAt(), event.getEstimation()),
                        (current, candidate) -> candidate.enteredAt().isBefore(current.enteredAt()) ? current : candidate));
        return entries;
    }

    private int completedWorkAt(List<SprintIssueData> issues,
                                Map<Integer, ScopeEntry> scopeEntries,
                                ZonedDateTime moment,
                                ZonedDateTime sprintEnd) {

        int completedWork = 0;
        for (SprintIssueData issue : issues) {
            if (!issue.completed()) {
                continue;
            }
            ScopeEntry entry = scopeEntries.get(issue.issueId());
            if (!effectiveCompletionTime(issue, entry, sprintEnd).isAfter(moment)) {
                completedWork += entry != null ? entry.estimation() : issue.estimation();
            }
        }
        return completedWork;
    }

    private ZonedDateTime effectiveCompletionTime(SprintIssueData issue,
                                                  ScopeEntry entry,
                                                  ZonedDateTime sprintEnd) {

        ZonedDateTime completionTime = issue.completedAt() != null ? issue.completedAt() : sprintEnd;
        return entry != null && entry.enteredAt().isAfter(completionTime) ? entry.enteredAt() : completionTime;
    }

    private int totalScopeAt(SprintAnalyticsData data, boolean scopeHistoryAvailable, ZonedDateTime moment) {

        if (!scopeHistoryAvailable) {
            return Math.max(0, data.issues().stream()
                    .mapToInt(SprintIssueData::estimation)
                    .sum());
        }

        Map<Integer, Integer> estimationsInScope = new HashMap<>();
        data.scopeEvents().stream()
                .filter(event -> !event.getOccurredAt().isAfter(moment))
                .sorted(Comparator.comparing(SprintScopeEvent::getOccurredAt))
                .forEach(event -> {
                    if (event.getType() == SprintScopeEventType.REMOVED) {
                        estimationsInScope.remove(event.getIssueId());
                    } else {
                        estimationsInScope.put(event.getIssueId(), event.getEstimation());
                    }
                });

        int scope = estimationsInScope.values().stream()
                .mapToInt(Integer::intValue)
                .sum();
        return Math.max(0, scope);
    }
}