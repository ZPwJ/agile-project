package io.github.student.agile.resource.service;

import io.github.student.agile.exception.definition.SprintNotStartedException;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintScopeEvent;
import io.github.student.agile.resource.dto.BurndownPointDTO;
import io.github.student.agile.resource.dto.BurndownPointType;
import io.github.student.agile.resource.dto.SprintBurndownDTO;
import io.github.student.agile.resource.repository.IssueRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static io.github.student.agile.resource.domain.dictionary.SprintScopeEventType.REMOVED;
import static io.github.student.agile.resource.domain.dictionary.SprintScopeEventType.START;
import static io.github.student.agile.resource.dto.BurndownPointType.CURRENT;
import static io.github.student.agile.resource.dto.BurndownPointType.END_OF_DAY;
import static java.lang.Boolean.TRUE;

/**
 * Burndown scope policy:
 * - remaining work comes from SprintScopeEvent: START and ADDED put an issue into the scope, REMOVED takes it out, from the moment of the event;
 * - estimations are frozen at event time, later estimation edits are not reconstructed;
 * - the completion time of a removed issue comes from Issue.completedAt, so it is lost when the issue is deleted;
 * - without a START event of this sprint (no or partial history) only the first and the last point are returned and historyComplete is false.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class SprintBurndownServiceImpl implements SprintBurndownService {

    private static final String ESTIMATION_UNIT = "STORY_POINTS";

    private final SprintAnalyticsDataProvider sprintAnalyticsDataProvider;
    private final IssueRepository issueRepository;
    private final Clock clock;

    @Override
    public SprintBurndownDTO getSprintBurndown(Integer sprintId) {

        SprintAnalyticsData data = sprintAnalyticsDataProvider.getSprintAnalyticsData(sprintId);
        Sprint sprint = data.sprint();
        ZonedDateTime start = resolveStart(data);

        if (!isStarted(sprint) || start == null) {
            throw new SprintNotStartedException();
        }

        boolean finished = TRUE.equals(sprint.getIsDone());
        boolean historyComplete = hasStartEvent(data.scopeEvents());
        ZonedDateTime end = resolveEnd(sprint, finished, start);
        BurndownPointType lastPointType = finished ? END_OF_DAY : CURRENT;

        List<BurndownPointDTO> points = historyComplete
                ? buildPoints(data, start, end, lastPointType)
                : buildPointsWithoutHistory(data.issues(), start, end, lastPointType);

        return SprintBurndownDTO.builder()
                .sprintId(sprint.getId())
                .sprintName(sprint.getName())
                .projectId(sprint.getProject().getId())
                .startDate(sprint.getStartDate())
                .endDate(sprint.getEndDate())
                .estimationUnit(ESTIMATION_UNIT)
                .historyComplete(historyComplete)
                .points(points)
                .build();
    }

    private boolean isStarted(Sprint sprint) {
        return TRUE.equals(sprint.getActive()) || TRUE.equals(sprint.getIsDone());
    }

    private boolean hasStartEvent(List<SprintScopeEvent> events) {

        return events.stream().anyMatch(event -> event.getType() == START);
    }

    private ZonedDateTime resolveStart(SprintAnalyticsData data) {

        ZonedDateTime start = data.scopeEvents().stream()
                .filter(event -> event.getType() == START)
                .map(SprintScopeEvent::getOccurredAt)
                .min(ZonedDateTime::compareTo)
                .orElse(data.sprint().getStartDate());

        return start == null ? null : start.withZoneSameInstant(ZoneOffset.UTC);
    }

    private ZonedDateTime resolveEnd(Sprint sprint, boolean finished, ZonedDateTime start) {

        ZonedDateTime end = finished && sprint.getEndDate() != null
                ? sprint.getEndDate().withZoneSameInstant(ZoneOffset.UTC)
                : ZonedDateTime.now(clock).withZoneSameInstant(ZoneOffset.UTC);

        return end.isBefore(start) ? start : end;
    }

    private List<BurndownPointDTO> buildPoints(SprintAnalyticsData data,
                                               ZonedDateTime start,
                                               ZonedDateTime end,
                                               BurndownPointType lastPointType) {

        Map<Integer, ZonedDateTime> completionTimes = completionTimes(data, end);
        List<BurndownPointDTO> points = new ArrayList<>();

        points.add(point(start, BurndownPointType.START, remainingWorkAt(data.scopeEvents(), completionTimes, start)));

        ZonedDateTime endOfDay = start.toLocalDate().plusDays(1).atStartOfDay(ZoneOffset.UTC);
        while (endOfDay.isBefore(end)) {
            points.add(point(endOfDay, END_OF_DAY, remainingWorkAt(data.scopeEvents(), completionTimes, endOfDay)));
            endOfDay = endOfDay.plusDays(1);
        }

        if (end.isAfter(start)) {
            points.add(point(end, lastPointType, remainingWorkAt(data.scopeEvents(), completionTimes, end)));
        }
        return points;
    }

    private List<BurndownPointDTO> buildPointsWithoutHistory(List<SprintIssueData> issues,
                                                             ZonedDateTime start,
                                                             ZonedDateTime end,
                                                             BurndownPointType lastPointType) {

        int initialScope = issues.stream()
                .mapToInt(SprintIssueData::estimation)
                .sum();
        int remainingWork = issues.stream()
                .filter(issue -> !issue.completed())
                .mapToInt(SprintIssueData::estimation)
                .sum();

        List<BurndownPointDTO> points = new ArrayList<>();
        points.add(point(start, BurndownPointType.START, initialScope));
        if (end.isAfter(start)) {
            points.add(point(end, lastPointType, remainingWork));
        }
        return points;
    }

    private Map<Integer, ZonedDateTime> completionTimes(SprintAnalyticsData data, ZonedDateTime end) {

        Map<Integer, ZonedDateTime> completionTimes = new HashMap<>();
        data.issues().stream()
                .filter(SprintIssueData::completed)
                .forEach(issue -> completionTimes.put(issue.issueId(),
                        issue.completedAt() != null ? issue.completedAt() : end));

        Set<Integer> sprintIssueIds = data.issues().stream()
                .map(SprintIssueData::issueId)
                .collect(Collectors.toSet());
        List<Integer> removedIssueIds = data.scopeEvents().stream()
                .map(SprintScopeEvent::getIssueId)
                .filter(issueId -> !sprintIssueIds.contains(issueId))
                .distinct()
                .toList();

        if (!removedIssueIds.isEmpty()) {
            issueRepository.findAllById(removedIssueIds).stream()
                    .filter(issue -> issue.getCompletedAt() != null)
                    .forEach(issue -> completionTimes.put(issue.getId(), issue.getCompletedAt()));
        }
        return completionTimes;
    }

    private int remainingWorkAt(List<SprintScopeEvent> scopeEvents,
                                Map<Integer, ZonedDateTime> completionTimes,
                                ZonedDateTime moment) {

        Map<Integer, Integer> scope = new HashMap<>();
        for (SprintScopeEvent event : scopeEvents) {
            if (event.getOccurredAt().isAfter(moment)) {
                continue;
            }
            if (event.getType() == REMOVED) {
                scope.remove(event.getIssueId());
            } else {
                scope.put(event.getIssueId(), event.getEstimation());
            }
        }

        return scope.entrySet().stream()
                .filter(entry -> !isCompletedAt(completionTimes.get(entry.getKey()), moment))
                .mapToInt(Map.Entry::getValue)
                .sum();
    }

    private boolean isCompletedAt(ZonedDateTime completedAt, ZonedDateTime moment) {
        return completedAt != null && !completedAt.isAfter(moment);
    }

    private BurndownPointDTO point(ZonedDateTime date, BurndownPointType type, int remainingWork) {
        return BurndownPointDTO.builder()
                .date(date)
                .type(type)
                .remainingWork(Math.max(0, remainingWork))
                .build();
    }
}
