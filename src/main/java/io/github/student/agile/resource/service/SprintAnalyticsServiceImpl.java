package io.github.student.agile.resource.service;

import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueHistory;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.BurndownDTO;
import io.github.student.agile.resource.dto.BurndownPointDTO;
import io.github.student.agile.resource.dto.BurnupDTO;
import io.github.student.agile.resource.dto.BurnupPointDTO;
import io.github.student.agile.resource.dto.SprintReportDTO;
import io.github.student.agile.resource.repository.IssueHistoryRepository;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.partitioningBy;
import static java.util.stream.Collectors.toList;

@Service
@RequiredArgsConstructor
public class SprintAnalyticsServiceImpl implements SprintAnalyticsService {
    private static final String UNIT = "STORY_POINTS";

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

        List<SprintTimeline.Day> days = SprintTimeline.days(sprint);
        if (days.isEmpty()) {   // sprint not started yet - nothing to draw
            return burndown(new ArrayList<>());
        }

        ZonedDateTime closedAt = sprint.getClosedAt();
        List<IssueHistory> history = issueHistoryRepository.findAllForIssuesEverInSprint(sprintId);
        List<Issue> current = history.isEmpty() ? issueRepository.findAllBySprint(sprint) : List.of();
        // sprints without history (data from before V3): scope is constant, completion dates are unknown
        int flatRemaining = sumEstimation(current.stream().map(Issue::getEstimation).toList());

        List<BurndownPointDTO> points = new ArrayList<>();
        for (SprintTimeline.Day day : days) {
            int remaining = history.isEmpty() ? flatRemaining : remainingAt(history, sprintId, closedAt, day.moment());
            points.add(BurndownPointDTO.builder().date(day.date()).remaining(remaining).build());
        }
        return burndown(points);
    }

    private BurndownDTO burndown(List<BurndownPointDTO> points) {
        return BurndownDTO.builder().unit(UNIT).points(points).build();
    }

    @Override
    public BurnupDTO getSprintBurnup(Integer sprintId) {
        Sprint sprint = sprintRepository.findById(sprintId).orElseThrow(() -> new ResourceNotFoundException(SPRINT_DOES_NOT_EXISTS));

        List<SprintTimeline.Day> days = SprintTimeline.days(sprint);
        if (days.isEmpty()) {   // sprint not started yet - nothing to draw
            return burnup(new ArrayList<>());
        }

        ZonedDateTime closedAt = sprint.getClosedAt();
        List<IssueHistory> history = issueHistoryRepository.findAllForIssuesEverInSprint(sprintId);

        // sprints without history (data from before V3): completion dates and scope over time are unknown,
        // so "completed" is a flat line from the issues currently in the sprint and "totalScope" is null
        int flatCompleted = 0;
        if (history.isEmpty()) {
            flatCompleted = sumEstimation(issueRepository.findAllBySprint(sprint).stream()
                    .filter(this::isDone)
                    .map(Issue::getEstimation)
                    .toList());
        }

        List<BurnupPointDTO> points = new ArrayList<>();
        for (SprintTimeline.Day day : days) {
            if (history.isEmpty()) {
                points.add(BurnupPointDTO.builder().date(day.date()).completed(flatCompleted).totalScope(null).build());
                continue;
            }
            List<IssueHistory> inSprint = inSprintAt(history, sprintId, closedAt, day.moment());
            points.add(BurnupPointDTO.builder()
                    .date(day.date())
                    .completed(nonNegative(inSprint.stream().filter(h -> isDone(h, sprintId))))
                    .totalScope(nonNegative(inSprint.stream()))
                    .build());
        }
        return burnup(points);
    }

    private BurnupDTO burnup(List<BurnupPointDTO> points) {
        return BurnupDTO.builder().unit(UNIT).points(points).build();
    }

    // sum of estimations of issues that are in the sprint at the moment and are not done; never below 0
    private int remainingAt(List<IssueHistory> history, Integer sprintId, ZonedDateTime closedAt, ZonedDateTime moment) {
        return nonNegative(inSprintAt(history, sprintId, closedAt, moment).stream().filter(h -> !isDone(h, sprintId)));
    }

    // issues that belong to the sprint at the given moment (state from history, so only this sprint's issues)
    private List<IssueHistory> inSprintAt(List<IssueHistory> history, Integer sprintId, ZonedDateTime closedAt, ZonedDateTime moment) {
        return stateAt(history, moment).stream()
                .filter(h -> wasInSprintAtEnd(h, sprintId, closedAt))
                .toList();
    }

    private int nonNegative(Stream<IssueHistory> issues) {
        return Math.max(0, sumEstimation(issues.map(IssueHistory::getEstimation).toList()));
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