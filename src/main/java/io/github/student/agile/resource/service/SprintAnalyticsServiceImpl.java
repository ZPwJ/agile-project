package io.github.student.agile.resource.service;

import io.github.student.agile.exception.definition.BusinessRuleException;
import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueHistory;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.BurndownDTO;
import io.github.student.agile.resource.dto.BurndownPointDTO;
import io.github.student.agile.resource.dto.BurnupDTO;
import io.github.student.agile.resource.dto.BurnupPointDTO;
import io.github.student.agile.resource.dto.SprintComparisonDTO;
import io.github.student.agile.resource.dto.SprintComparisonItemDTO;
import io.github.student.agile.resource.dto.SprintReportDTO;
import io.github.student.agile.resource.repository.IssueHistoryRepository;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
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
    private final ProjectRepository projectRepository;

    @Override
    public SprintReportDTO getSprintReport(Integer sprintId) {
        Sprint sprint = sprintRepository.findById(sprintId)
                .orElseThrow(() -> new ResourceNotFoundException(SPRINT_DOES_NOT_EXISTS));
        return buildSprintReport(sprint);
    }

    @Override
    public BurndownDTO getSprintBurndown(Integer sprintId) {
        Sprint sprint = sprintRepository.findById(sprintId)
                .orElseThrow(() -> new ResourceNotFoundException(SPRINT_DOES_NOT_EXISTS));

        List<SprintTimeline.Day> days = SprintTimeline.days(sprint);
        if (days.isEmpty()) {
            return burndown(new ArrayList<>());
        }

        ZonedDateTime closedAt = sprint.getClosedAt();
        List<IssueHistory> history = issueHistoryRepository.findAllForIssuesEverInSprint(sprintId);
        List<Issue> current = history.isEmpty() ? issueRepository.findAllBySprint(sprint) : List.of();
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
        Sprint sprint = sprintRepository.findById(sprintId)
                .orElseThrow(() -> new ResourceNotFoundException(SPRINT_DOES_NOT_EXISTS));

        List<SprintTimeline.Day> days = SprintTimeline.days(sprint);
        if (days.isEmpty()) {
            return burnup(new ArrayList<>());
        }

        ZonedDateTime closedAt = sprint.getClosedAt();
        List<IssueHistory> history = issueHistoryRepository.findAllForIssuesEverInSprint(sprintId);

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

    @Override
    public SprintComparisonDTO compareProjectSprints(Integer projectId, LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new BusinessRuleException("Parameter 'from' cannot be after 'to'");
        }

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException(PROJECT_DOES_NOT_EXISTS));

        List<SprintComparisonItemDTO> items = sprintRepository.findAllByProjectId(projectId).stream()
                .filter(sprint -> matchesDateFilter(sprint, from, to))
                .sorted(Comparator.comparing(Sprint::getStartDate, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(Sprint::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(this::toComparisonItem)
                .toList();

        int totalVelocity = items.stream()
                .mapToInt(item -> item.getVelocity() != null ? item.getVelocity() : 0)
                .sum();
        double averageVelocity = items.isEmpty()
                ? 0.0
                : Math.round(((double) totalVelocity / items.size()) * 100.0) / 100.0;

        return SprintComparisonDTO.builder()
                .projectId(project.getId())
                .projectName(project.getName())
                .from(from)
                .to(to)
                .sprintCount(items.size())
                .totalVelocity(totalVelocity)
                .averageVelocity(averageVelocity)
                .sprints(items)
                .build();
    }

    @Override
    public String exportSprintReportCsv(Integer sprintId) {
        SprintReportDTO report = getSprintReport(sprintId);
        StringBuilder sb = new StringBuilder();
        sb.append("sprintId,sprintName,projectId,startDate,endDate,initialIssueCount,doneCount,notDoneCount,velocity,remainingEstimation\n");
        sb.append(report.getId()).append(',')
                .append(escapeCsv(report.getName())).append(',')
                .append(report.getProjectId()).append(',')
                .append(formatDate(report.getStartDate())).append(',')
                .append(formatDate(report.getEndDate())).append(',')
                .append(report.getInitialIssueCount()).append(',')
                .append(report.getDoneCount()).append(',')
                .append(report.getNotDoneCount()).append(',')
                .append(report.getVelocity()).append(',')
                .append(report.getRemainingEstimation())
                .append('\n');
        return sb.toString();
    }

    @Override
    public String exportProjectSprintsComparisonCsv(Integer projectId, LocalDate from, LocalDate to) {
        SprintComparisonDTO comparison = compareProjectSprints(projectId, from, to);
        StringBuilder sb = new StringBuilder();
        sb.append("sprintId,sprintName,projectId,startDate,endDate,closedAt,active,isDone,initialIssueCount,doneCount,notDoneCount,velocity,remainingEstimation,completionRate\n");
        for (SprintComparisonItemDTO item : comparison.getSprints()) {
            sb.append(item.getSprintId()).append(',')
                    .append(escapeCsv(item.getSprintName())).append(',')
                    .append(comparison.getProjectId()).append(',')
                    .append(formatDate(item.getStartDate())).append(',')
                    .append(formatDate(item.getEndDate())).append(',')
                    .append(formatDate(item.getClosedAt())).append(',')
                    .append(item.getActive() != null ? item.getActive() : "").append(',')
                    .append(item.getIsDone() != null ? item.getIsDone() : "").append(',')
                    .append(item.getInitialIssueCount()).append(',')
                    .append(item.getDoneCount()).append(',')
                    .append(item.getNotDoneCount()).append(',')
                    .append(item.getVelocity()).append(',')
                    .append(item.getRemainingEstimation()).append(',')
                    .append(String.format(Locale.US, "%.2f", item.getCompletionRate()))
                    .append('\n');
        }
        return sb.toString();
    }

    private SprintComparisonItemDTO toComparisonItem(Sprint sprint) {
        SprintReportDTO report = buildSprintReport(sprint);
        int totalIssues = report.getDoneCount() + report.getNotDoneCount();
        double completionRate = totalIssues == 0
                ? 0.0
                : Math.round(((double) report.getDoneCount() * 100.0 / totalIssues) * 100.0) / 100.0;

        return SprintComparisonItemDTO.builder()
                .sprintId(sprint.getId())
                .sprintName(sprint.getName())
                .startDate(sprint.getStartDate())
                .endDate(sprint.getEndDate())
                .closedAt(sprint.getClosedAt())
                .active(sprint.getActive())
                .isDone(sprint.getIsDone())
                .initialIssueCount(report.getInitialIssueCount())
                .doneCount(report.getDoneCount())
                .notDoneCount(report.getNotDoneCount())
                .velocity(report.getVelocity())
                .remainingEstimation(report.getRemainingEstimation())
                .completionRate(completionRate)
                .build();
    }

    private boolean matchesDateFilter(Sprint sprint, LocalDate from, LocalDate to) {
        if (from == null && to == null) {
            return true;
        }
        if (sprint.getStartDate() == null) {
            return false;
        }
        LocalDate sprintStart = sprint.getStartDate().toLocalDate();
        ZonedDateTime effectiveEnd = sprint.getClosedAt() != null ? sprint.getClosedAt() : sprint.getEndDate();
        LocalDate sprintEnd = effectiveEnd != null ? effectiveEnd.toLocalDate() : sprintStart;

        if (from != null && sprintEnd.isBefore(from)) {
            return false;
        }
        if (to != null && sprintStart.isAfter(to)) {
            return false;
        }
        return true;
    }

    private SprintReportDTO buildSprintReport(Sprint sprint) {
        Integer sprintId = sprint.getId();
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

    private String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        boolean mustQuote = value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r");
        if (!mustQuote) {
            return value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private String formatDate(ZonedDateTime dateTime) {
        return dateTime != null ? DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(dateTime) : "";
    }

    private BurnupDTO burnup(List<BurnupPointDTO> points) {
        return BurnupDTO.builder().unit(UNIT).points(points).build();
    }

    private int remainingAt(List<IssueHistory> history, Integer sprintId, ZonedDateTime closedAt, ZonedDateTime moment) {
        return nonNegative(inSprintAt(history, sprintId, closedAt, moment).stream().filter(h -> !isDone(h, sprintId)));
    }

    private List<IssueHistory> inSprintAt(List<IssueHistory> history, Integer sprintId, ZonedDateTime closedAt, ZonedDateTime moment) {
        return stateAt(history, moment).stream()
                .filter(h -> wasInSprintAtEnd(h, sprintId, closedAt))
                .toList();
    }

    private int nonNegative(Stream<IssueHistory> issues) {
        return Math.max(0, sumEstimation(issues.map(IssueHistory::getEstimation).toList()));
    }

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

    private Collection<IssueHistory> stateAt(List<IssueHistory> history, ZonedDateTime moment) {
        Map<Integer, IssueHistory> state = new HashMap<>();
        for (IssueHistory h : history) {
            if (!h.getChangedAt().isAfter(moment)) {
                state.put(h.getIssueId(), h);
            }
        }
        return state.values();
    }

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