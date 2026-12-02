package io.github.student.agile.resource.service;

import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueHistory;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.BurndownDTO;
import io.github.student.agile.resource.dto.BurndownPointDTO;
import io.github.student.agile.resource.dto.SprintReportDTO;
import io.github.student.agile.resource.repository.IssueHistoryRepository;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.partitioningBy;
import static java.util.stream.Collectors.toList;

@Service
@RequiredArgsConstructor
public class SprintAnalyticsServiceImpl implements SprintAnalyticsService {
    private static final String BURNDOWN_UNIT = "STORY_POINTS";

    private final SprintRepository sprintRepository;
    private final IssueRepository issueRepository;
    private final IssueHistoryRepository issueHistoryRepository;

    @Override
    public SprintReportDTO getSprintReport(Integer sprintId) {
        Sprint sprint = sprintRepository.findById(sprintId).orElseThrow(() -> new ResourceNotFoundException(SPRINT_DOES_NOT_EXISTS));

        List<IssueHistory> history = issueHistoryRepository.findAllForIssuesEverInSprint(sprintId);
        if (history.isEmpty()) {
            return reportFromCurrentIssues(sprint);
        }

        ZonedDateTime closedAt = sprint.getClosedAt();
        ZonedDateTime end = closedAt != null ? closedAt : ZonedDateTime.now();
        ZonedDateTime start = sprint.getStartDate() != null ? sprint.getStartDate() : end;

        int initialIssueCount = (int) stateAt(history, start).stream()
                .filter(h -> sprintId.equals(h.getSprintId()))
                .count();

        Map<Boolean, List<Integer>> estimationsByDone = stateAt(history, end).stream()
                .filter(h -> wasInSprintAtEnd(h, sprintId, closedAt))
                .collect(partitioningBy(h -> isDone(h, sprintId), mapping(IssueHistory::getEstimation, toList())));

        return report(sprint, initialIssueCount, estimationsByDone);
    }

    @Override
    public BurndownDTO getSprintBurndown(Integer sprintId) {
        Sprint sprint = sprintRepository.findById(sprintId).orElseThrow(() -> new ResourceNotFoundException(SPRINT_DOES_NOT_EXISTS));

        ZonedDateTime start = sprint.getStartDate();
        if (start == null) {   // sprint not started yet - nothing to draw
            return burndown(new ArrayList<>());
        }

        ZoneId zone = start.getZone();
        ZonedDateTime closedAt = sprint.getClosedAt();
        ZonedDateTime now = closedAt != null ? closedAt : ZonedDateTime.now(zone);
        LocalDate firstDay = start.toLocalDate();
        LocalDate lastDay = now.withZoneSameInstant(zone).toLocalDate();
        if (sprint.getEndDate() != null) {
            LocalDate endDay = sprint.getEndDate().withZoneSameInstant(zone).toLocalDate();
            lastDay = endDay.isBefore(lastDay) ? endDay : lastDay;
        }
        if (lastDay.isBefore(firstDay)) {
            lastDay = firstDay;
        }

        List<IssueHistory> history = issueHistoryRepository.findAllForIssuesEverInSprint(sprintId);
        List<Issue> current = history.isEmpty() ? issueRepository.findAllBySprint(sprint) : List.of();
        // sprints without history (data from before V3): scope is constant, completion dates are unknown
        int flatRemaining = sumEstimation(current.stream().map(Issue::getEstimation).toList());

        List<BurndownPointDTO> points = new ArrayList<>();
        for (LocalDate day = firstDay; !day.isAfter(lastDay); day = day.plusDays(1)) {
            int remaining;
            if (history.isEmpty()) {
                remaining = flatRemaining;
            } else {
                // first point = state at the sprint start, next ones = state at the end of the day (but not after "now")
                ZonedDateTime moment = day.equals(firstDay) ? start : endOfDay(day, zone, now);
                remaining = remainingAt(history, sprintId, closedAt, moment);
            }
            points.add(BurndownPointDTO.builder().date(day).remaining(remaining).build());
        }
        return burndown(points);
    }

    private BurndownDTO burndown(List<BurndownPointDTO> points) {
        return BurndownDTO.builder().unit(BURNDOWN_UNIT).points(points).build();
    }

    // sum of estimations of issues that are in the sprint at the moment and are not done; never below 0
    private int remainingAt(List<IssueHistory> history, Integer sprintId, ZonedDateTime closedAt, ZonedDateTime moment) {
        List<Integer> estimations = stateAt(history, moment).stream()
                .filter(h -> wasInSprintAtEnd(h, sprintId, closedAt))
                .filter(h -> !isDone(h, sprintId))
                .map(IssueHistory::getEstimation)
                .toList();
        return Math.max(0, sumEstimation(estimations));
    }

    private ZonedDateTime endOfDay(LocalDate day, ZoneId zone, ZonedDateTime now) {
        ZonedDateTime end = day.plusDays(1).atStartOfDay(zone).minusNanos(1);
        return end.isAfter(now) ? now : end;
    }

    // sprints without history (data from before V3) are reported from the issues currently in the sprint
    private SprintReportDTO reportFromCurrentIssues(Sprint sprint) {
        List<Issue> current = issueRepository.findAllBySprint(sprint);
        Map<Boolean, List<Integer>> estimationsByDone = current.stream()
                .collect(partitioningBy(this::isDone, mapping(Issue::getEstimation, toList())));
        return report(sprint, current.size(), estimationsByDone);
    }

    private SprintReportDTO report(Sprint sprint, int initialIssueCount, Map<Boolean, List<Integer>> estimationsByDone) {
        List<Integer> done = estimationsByDone.get(true);
        List<Integer> notDone = estimationsByDone.get(false);
        return SprintReportDTO.builder()
                .id(sprint.getId())
                .name(sprint.getName())
                .projectId(sprint.getProject().getId())
                .startDate(sprint.getStartDate())
                .endDate(sprint.getEndDate())
                .initialIssueCount(initialIssueCount)
                .doneCount(done.size())
                .notDoneCount(notDone.size())
                .velocity(sumEstimation(done))
                .remainingEstimation(sumEstimation(notDone))
                .build();
    }

    // state of each issue at the given moment = its latest history entry not after that moment
    private Collection<IssueHistory> stateAt(List<IssueHistory> history, ZonedDateTime moment) {
        Map<Integer, IssueHistory> state = new HashMap<>();
        for (IssueHistory h : history) {   // ordered by changedAt, id
            if (!h.getChangedAt().isAfter(moment)) {
                state.put(h.getIssueId(), h);
            }
        }
        return state.values();
    }

    // still in the sprint, or moved out by stopSprint (close snapshots carry exactly closedAt)
    private boolean wasInSprintAtEnd(IssueHistory h, Integer sprintId, ZonedDateTime closedAt) {
        return sprintId.equals(h.getSprintId())
                || (closedAt != null && h.getSprintId() == null && h.getChangedAt().isEqual(closedAt));
    }

    private boolean isDone(IssueHistory h, Integer sprintId) {
        return sprintId.equals(h.getSprintId()) && DONE.getStatusID().equals(h.getStatusId());
    }

    private boolean isDone(Issue issue) {
        return issue.getIssueStatus() != null && DONE.getStatusID().equals(issue.getIssueStatus().getId());
    }

    private int sumEstimation(List<Integer> estimations) {
        return estimations.stream().filter(Objects::nonNull).mapToInt(Integer::intValue).sum();
    }
}