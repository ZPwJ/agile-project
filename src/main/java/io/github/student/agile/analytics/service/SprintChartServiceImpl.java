package io.github.student.agile.analytics.service;

import io.github.student.agile.analytics.domain.SprintEvent;
import io.github.student.agile.analytics.domain.SprintEventType;
import io.github.student.agile.analytics.dto.BurndownDTO;
import io.github.student.agile.analytics.dto.BurndownPointDTO;
import io.github.student.agile.analytics.dto.BurnupDTO;
import io.github.student.agile.analytics.dto.BurnupPointDTO;
import io.github.student.agile.analytics.dto.EstimationUnit;
import io.github.student.agile.analytics.dto.SprintState;
import io.github.student.agile.analytics.exception.AnalyticsException;
import io.github.student.agile.analytics.repository.SprintEventRepository;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.repository.SprintRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Sprint charts service. Burndown (WF-3) and burnup (WF-4) follow docs/analytics.md.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class SprintChartServiceImpl implements SprintChartService {

    private static final LocalTime END_OF_DAY_UTC = LocalTime.of(23, 59, 59);

    private final SprintRepository sprintRepository;
    private final SprintEventRepository sprintEventRepository;
    private final ProjectAccessGuard projectAccessGuard;
    private final Clock clock;

    @Override
    public BurndownDTO getBurndown(Integer sprintId) {
        List<ChartSnapshot> snapshots = calculateTimelineSnapshots(sprintId);
        if (snapshots.isEmpty()) {
            return BurndownDTO.builder()
                    .sprintId(sprintId)
                    .unit(EstimationUnit.STORY_POINTS)
                    .historyAvailable(false)
                    .points(List.of())
                    .build();
        }

        List<BurndownPointDTO> points = snapshots.stream()
                .map(s -> BurndownPointDTO.builder()
                        .timestamp(s.timestamp())
                        .remaining(s.remaining())
                        .build())
                .toList();

        return BurndownDTO.builder()
                .sprintId(sprintId)
                .unit(EstimationUnit.STORY_POINTS)
                .historyAvailable(true)
                .points(points)
                .build();
    }

    @Override
    public BurnupDTO getBurnup(Integer sprintId) {
        List<ChartSnapshot> snapshots = calculateTimelineSnapshots(sprintId);
        if (snapshots.isEmpty()) {
            return BurnupDTO.builder()
                    .sprintId(sprintId)
                    .unit(EstimationUnit.STORY_POINTS)
                    .historyAvailable(false)
                    .points(List.of())
                    .build();
        }

        List<BurnupPointDTO> points = snapshots.stream()
                .map(s -> BurnupPointDTO.builder()
                        .timestamp(s.timestamp())
                        .completed(s.completed())
                        .totalScope(s.totalScope())
                        .build())
                .toList();

        return BurnupDTO.builder()
                .sprintId(sprintId)
                .unit(EstimationUnit.STORY_POINTS)
                .historyAvailable(true)
                .points(points)
                .build();
    }

    private List<ChartSnapshot> calculateTimelineSnapshots(Integer sprintId) {
        Sprint sprint = sprintRepository.findById(sprintId)
                .orElseThrow(AnalyticsException::sprintNotFound);
        projectAccessGuard.ensureMember(sprint.getProject());

        SprintState state = SprintState.of(sprint);
        if (state == SprintState.PLANNED || sprint.getStartDate() == null) {
            return List.of();
        }

        Instant start = sprint.getStartDate().toInstant();
        List<SprintEvent> allEvents = sprintEventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId());
        if (allEvents.isEmpty() || !hasBaselineHistory(allEvents, start)) {
            return List.of();
        }

        Instant end = resolveEndInstant(sprint, state, start);
        List<SprintEvent> relevantEvents = allEvents.stream()
                .filter(event -> !event.getOccurredAt().isAfter(end))
                .toList();

        return buildSnapshots(relevantEvents, buildTimestamps(start, end));
    }

    private boolean hasBaselineHistory(List<SprintEvent> events, Instant start) {
        return events.stream()
                .anyMatch(event -> event.getType() == SprintEventType.ADDED && event.getOccurredAt().equals(start));
    }

    private Instant resolveEndInstant(Sprint sprint, SprintState state, Instant start) {
        Instant now = Instant.now(clock);
        Instant effectiveEnd = now;
        if (state == SprintState.FINISHED && sprint.getEndDate() != null) {
            Instant sprintEnd = sprint.getEndDate().toInstant();
            if (sprintEnd.isBefore(effectiveEnd)) {
                effectiveEnd = sprintEnd;
            }
        }
        return effectiveEnd.isBefore(start) ? start : effectiveEnd;
    }

    private List<Instant> buildTimestamps(Instant start, Instant end) {
        Set<Instant> timestamps = new LinkedHashSet<>();
        timestamps.add(start);

        LocalDate startDate = start.atZone(ZoneOffset.UTC).toLocalDate();
        LocalDate endDate = end.atZone(ZoneOffset.UTC).toLocalDate();
        for (LocalDate day = startDate; !day.isAfter(endDate); day = day.plusDays(1)) {
            Instant dayEnd = day.atTime(END_OF_DAY_UTC).toInstant(ZoneOffset.UTC);
            if (!dayEnd.isBefore(start) && dayEnd.isBefore(end)) {
                timestamps.add(dayEnd);
            }
        }

        timestamps.add(end);
        return List.copyOf(timestamps);
    }

    private List<ChartSnapshot> buildSnapshots(List<SprintEvent> events, List<Instant> timestamps) {
        Map<Integer, Integer> estimations = new HashMap<>();
        Set<Integer> completedIssues = new HashSet<>();
        int eventIndex = 0;
        List<ChartSnapshot> snapshots = new ArrayList<>(timestamps.size());

        for (Instant timestamp : timestamps) {
            while (eventIndex < events.size() && !events.get(eventIndex).getOccurredAt().isAfter(timestamp)) {
                applyEvent(events.get(eventIndex), estimations, completedIssues);
                eventIndex++;
            }

            int totalScope = Math.max(0, estimations.values().stream().mapToInt(Integer::intValue).sum());
            int completedScope = completedIssues.stream()
                    .filter(estimations::containsKey)
                    .mapToInt(issueId -> estimations.getOrDefault(issueId, 0))
                    .sum();
            int completed = Math.max(0, Math.min(totalScope, completedScope));
            int remaining = Math.max(0, totalScope - completed);

            snapshots.add(new ChartSnapshot(timestamp, completed, totalScope, remaining));
        }

        return snapshots;
    }

    private void applyEvent(SprintEvent event, Map<Integer, Integer> estimations, Set<Integer> completedIssues) {
        Integer issueId = event.getIssueId();
        int est = event.getEstimation() != null ? Math.max(0, event.getEstimation()) : 0;

        switch (event.getType()) {
            case ADDED, ESTIMATION_CHANGED -> estimations.put(issueId, est);
            case REMOVED -> {
                estimations.remove(issueId);
                completedIssues.remove(issueId);
            }
            case COMPLETED -> {
                if (!estimations.containsKey(issueId) && event.getEstimation() != null) {
                    estimations.put(issueId, est);
                }
                completedIssues.add(issueId);
            }
            
        }
    }

    private record ChartSnapshot(Instant timestamp, int completed, int totalScope, int remaining) {
    }
}