package io.github.student.agile.analytics;

import io.github.student.agile.common.exception.BusinessRuleException;
import io.github.student.agile.common.exception.ResourceNotFoundException;
import io.github.student.agile.issue.AuditRevisionEntity;
import io.github.student.agile.issue.Estimation;
import io.github.student.agile.issue.EstimationUnit;
import io.github.student.agile.issue.Issue;
import io.github.student.agile.issue.IssueRepository;
import io.github.student.agile.project.Project;
import io.github.student.agile.project.ProjectRepository;
import io.github.student.agile.sprint.Sprint;
import io.github.student.agile.sprint.SprintRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.hibernate.envers.AuditReader;
import org.hibernate.envers.AuditReaderFactory;
import org.hibernate.envers.RevisionType;
import org.hibernate.envers.query.AuditEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

import static io.github.student.agile.common.exception.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static io.github.student.agile.common.exception.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.dictionary.IssueStatusID.DONE;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.partitioningBy;
import static java.util.stream.Collectors.toList;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
class SprintAnalyticsServiceImpl implements SprintAnalyticsService {
    private static final EstimationUnit DEFAULT_UNIT = EstimationUnit.STORY_POINTS;

    private final SprintRepository sprintRepository;
    private final IssueRepository issueRepository;
    private final ProjectRepository projectRepository;
    private final EntityManager entityManager;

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
            return burndown(new ArrayList<>(), DEFAULT_UNIT);
        }

        ZonedDateTime closedAt = sprint.getClosedAt();
        List<IssueSnapshot> history = loadSprintHistory(sprintId);

        if (history.isEmpty()) {
            List<Estimation> currentEstimations = issueRepository.findAllBySprint(sprint).stream()
                    .map(Issue::getEstimation)
                    .toList();
            Estimation totalRemaining = sumEstimation(currentEstimations);
            List<BurndownPointDTO> points = days.stream()
                    .map(day -> BurndownPointDTO.builder().date(day.date()).remaining(totalRemaining.value()).build())
                    .toList();
            return burndown(points, totalRemaining.unit());
        }

        EstimationUnit resolvedUnit = DEFAULT_UNIT;
        List<BurndownPointDTO> points = new ArrayList<>();
        for (SprintTimeline.Day day : days) {
            List<Estimation> remainingEstimations = inSprintAt(history, sprintId, closedAt, day.moment()).stream()
                    .filter(h -> !isDone(h, sprintId))
                    .map(IssueSnapshot::estimation)
                    .toList();
            Estimation remaining = sumEstimation(remainingEstimations);
            if (hasNonNullEstimation(remainingEstimations)) {
                resolvedUnit = remaining.unit();
            }
            points.add(BurndownPointDTO.builder().date(day.date()).remaining(remaining.value()).build());
        }
        return burndown(points, resolvedUnit);
    }

    private BurndownDTO burndown(List<BurndownPointDTO> points, EstimationUnit unit) {
        return BurndownDTO.builder().unit(unit.name()).points(points).build();
    }

    @Override
    public BurnupDTO getSprintBurnup(Integer sprintId) {
        Sprint sprint = sprintRepository.findById(sprintId)
                .orElseThrow(() -> new ResourceNotFoundException(SPRINT_DOES_NOT_EXISTS));

        List<SprintTimeline.Day> days = SprintTimeline.days(sprint);
        if (days.isEmpty()) {
            return burnup(new ArrayList<>(), DEFAULT_UNIT);
        }

        ZonedDateTime closedAt = sprint.getClosedAt();
        List<IssueSnapshot> history = loadSprintHistory(sprintId);

        if (history.isEmpty()) {
            List<Issue> current = issueRepository.findAllBySprint(sprint);
            EstimationUnit unit = resolveUnit(current.stream().map(Issue::getEstimation).toList());
            int flatCompleted = sumEstimation(current.stream()
                    .filter(this::isDone)
                    .map(Issue::getEstimation)
                    .toList()).value();
            List<BurnupPointDTO> points = days.stream()
                    .map(day -> BurnupPointDTO.builder().date(day.date()).completed(flatCompleted).totalScope(null).build())
                    .toList();
            return burnup(points, unit);
        }

        EstimationUnit resolvedUnit = DEFAULT_UNIT;
        List<BurnupPointDTO> points = new ArrayList<>();
        for (SprintTimeline.Day day : days) {
            List<IssueSnapshot> inSprint = inSprintAt(history, sprintId, closedAt, day.moment());
            List<Estimation> scopeEstimations = inSprint.stream().map(IssueSnapshot::estimation).toList();
            Estimation scope = sumEstimation(scopeEstimations);
            Estimation completed = sumEstimation(inSprint.stream()
                    .filter(h -> isDone(h, sprintId))
                    .map(IssueSnapshot::estimation)
                    .toList());
            if (hasNonNullEstimation(scopeEstimations)) {
                resolvedUnit = scope.unit();
            }
            points.add(BurnupPointDTO.builder()
                    .date(day.date())
                    .completed(completed.value())
                    .totalScope(scope.value())
                    .build());
        }
        return burnup(points, resolvedUnit);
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
        sb.append("sprintId,sprintName,projectId,startDate,endDate,initialIssueCount,doneCount,notDoneCount,velocity,remainingEstimation,estimationUnit\n");
        sb.append(report.getId()).append(',')
                .append(escapeCsv(report.getName())).append(',')
                .append(report.getProjectId()).append(',')
                .append(formatDate(report.getStartDate())).append(',')
                .append(formatDate(report.getEndDate())).append(',')
                .append(report.getInitialIssueCount()).append(',')
                .append(report.getDoneCount()).append(',')
                .append(report.getNotDoneCount()).append(',')
                .append(report.getVelocity()).append(',')
                .append(report.getRemainingEstimation()).append(',')
                .append(report.getUnit())
                .append('\n');
        return sb.toString();
    }

    @Override
    public String exportProjectSprintsComparisonCsv(Integer projectId, LocalDate from, LocalDate to) {
        SprintComparisonDTO comparison = compareProjectSprints(projectId, from, to);
        StringBuilder sb = new StringBuilder();
        sb.append("sprintId,sprintName,projectId,startDate,endDate,closedAt,active,isDone,initialIssueCount,doneCount,notDoneCount,velocity,remainingEstimation,estimationUnit,completionRate\n");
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
                    .append(item.getUnit()).append(',')
                    .append(String.format(Locale.US, "%.2f", item.getCompletionRate()))
                    .append('\n');
        }
        return sb.toString();
    }

    private List<IssueSnapshot> loadSprintHistory(Integer sprintId) {
        AuditReader auditReader = AuditReaderFactory.get(entityManager);
        @SuppressWarnings("unchecked")
        List<Integer> issueIds = auditReader.createQuery()
                .forRevisionsOfEntity(Issue.class, false, true)
                .addProjection(AuditEntity.id())
                .add(AuditEntity.relatedId("sprint").eq(sprintId))
                .getResultList()
                .stream()
                .map(id -> (Integer) id)
                .distinct()
                .toList();

        if (issueIds.isEmpty()) {
            return List.of();
        }

        @SuppressWarnings("unchecked")
        List<Object[]> rows = auditReader.createQuery()
                .forRevisionsOfEntity(Issue.class, false, true)
                .add(AuditEntity.id().in(issueIds))
                .addOrder(AuditEntity.revisionNumber().asc())
                .getResultList();

        List<IssueSnapshot> snapshots = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            Issue issue = (Issue) row[0];
            AuditRevisionEntity rev = (AuditRevisionEntity) row[1];
            RevisionType revType = (RevisionType) row[2];

            Integer revSprintId = (revType == RevisionType.DEL || issue.getSprint() == null)
                    ? null
                    : issue.getSprint().getId();
            Integer statusId = issue.getIssueStatus() == null ? null : issue.getIssueStatus().getId();

            snapshots.add(new IssueSnapshot(
                    issue.getId(),
                    revSprintId,
                    statusId,
                    issue.getEstimation(),
                    rev.getChangedAt()
            ));
        }
        return snapshots;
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
                .unit(report.getUnit())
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
        List<IssueSnapshot> history = loadSprintHistory(sprintId);
        if (history.isEmpty()) {
            return reportFromCurrentIssues(sprint);
        }

        ZonedDateTime closedAt = sprint.getClosedAt();
        ZonedDateTime end = closedAt != null ? closedAt : ZonedDateTime.now();
        ZonedDateTime start = sprint.getStartDate() != null ? sprint.getStartDate() : end;

        int initialIssueCount = (int) stateAt(history, start).stream()
                .filter(h -> sprintId.equals(h.sprintId()))
                .count();

        Map<Boolean, List<Estimation>> estimationsByDone = stateAt(history, end).stream()
                .filter(h -> wasInSprintAtEnd(h, sprintId, closedAt))
                .collect(partitioningBy(h -> isDone(h, sprintId), mapping(IssueSnapshot::estimation, toList())));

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

    private BurnupDTO burnup(List<BurnupPointDTO> points, EstimationUnit unit) {
        return BurnupDTO.builder().unit(unit.name()).points(points).build();
    }

    private List<IssueSnapshot> inSprintAt(List<IssueSnapshot> history, Integer sprintId, ZonedDateTime closedAt, ZonedDateTime moment) {
        return stateAt(history, moment).stream()
                .filter(h -> wasInSprintAtEnd(h, sprintId, closedAt))
                .toList();
    }

    private SprintReportDTO reportFromCurrentIssues(Sprint sprint) {
        List<Issue> current = issueRepository.findAllBySprint(sprint);
        Map<Boolean, List<Estimation>> estimationsByDone = current.stream()
                .collect(partitioningBy(this::isDone, mapping(Issue::getEstimation, toList())));
        return report(sprint, current.size(), estimationsByDone);
    }

    private SprintReportDTO report(Sprint sprint, int initialIssueCount, Map<Boolean, List<Estimation>> estimationsByDone) {
        List<Estimation> done = estimationsByDone.get(true);
        List<Estimation> notDone = estimationsByDone.get(false);
        List<Estimation> all = new ArrayList<>(done.size() + notDone.size());
        all.addAll(done);
        all.addAll(notDone);
        EstimationUnit unit = resolveUnit(all);
        Estimation totalDone = sumEstimation(done, unit);
        Estimation totalNotDone = sumEstimation(notDone, unit);
        return SprintReportDTO.builder()
                .id(sprint.getId())
                .name(sprint.getName())
                .projectId(sprint.getProject().getId())
                .startDate(sprint.getStartDate())
                .endDate(sprint.getEndDate())
                .initialIssueCount(initialIssueCount)
                .doneCount(done.size())
                .notDoneCount(notDone.size())
                .velocity(totalDone.value())
                .remainingEstimation(totalNotDone.value())
                .unit(unit)
                .build();
    }

    private Collection<IssueSnapshot> stateAt(List<IssueSnapshot> history, ZonedDateTime moment) {
        Map<Integer, IssueSnapshot> state = new HashMap<>();
        for (IssueSnapshot h : history) {
            if (!h.changedAt().isAfter(moment)) {
                state.put(h.issueId(), h);
            }
        }
        return state.values();
    }

    private boolean wasInSprintAtEnd(IssueSnapshot h, Integer sprintId, ZonedDateTime closedAt) {
        return sprintId.equals(h.sprintId())
                || (closedAt != null && h.sprintId() == null && h.changedAt().isEqual(closedAt));
    }

    private boolean isDone(IssueSnapshot h, Integer sprintId) {
        return sprintId.equals(h.sprintId()) && DONE.getStatusID().equals(h.statusId());
    }

    private boolean isDone(Issue issue) {
        return issue.getIssueStatus() != null && DONE.getStatusID().equals(issue.getIssueStatus().getId());
    }

    private boolean hasNonNullEstimation(List<Estimation> estimations) {
        return estimations.stream().anyMatch(Objects::nonNull);
    }

    private EstimationUnit resolveUnit(List<Estimation> estimations) {
        return estimations.stream()
                .filter(Objects::nonNull)
                .map(Estimation::unit)
                .findFirst()
                .orElse(DEFAULT_UNIT);
    }

    private Estimation sumEstimation(List<Estimation> estimations) {
        return sumEstimation(estimations, resolveUnit(estimations));
    }

    private Estimation sumEstimation(List<Estimation> estimations, EstimationUnit fallbackUnit) {
        EstimationUnit unit = hasNonNullEstimation(estimations) ? resolveUnit(estimations) : fallbackUnit;
        return estimations.stream()
                .filter(Objects::nonNull)
                .reduce(Estimation.zero(unit), Estimation::plus);
    }
}