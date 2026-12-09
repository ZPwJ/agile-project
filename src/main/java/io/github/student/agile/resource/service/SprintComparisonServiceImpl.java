package io.github.student.agile.resource.service;

import io.github.student.agile.exception.definition.InvalidDateRangeException;
import io.github.student.agile.exception.definition.NullIdentifierException;
import io.github.student.agile.exception.definition.ProjectNotFoundException;
import io.github.student.agile.exception.definition.SprintSnapshotNotFoundException;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueSnapshot;
import io.github.student.agile.resource.dto.ProjectSprintComparisonDTO;
import io.github.student.agile.resource.dto.SprintComparisonItemDTO;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintIssueSnapshotRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class SprintComparisonServiceImpl implements SprintComparisonService {

    private static final String ESTIMATION_UNIT = "STORY_POINTS";

    private static final Comparator<Sprint> SPRINT_ORDER = Comparator
            .comparing(Sprint::getStartDate, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(Sprint::getId, Comparator.nullsLast(Comparator.naturalOrder()));

    private final ProjectRepository projectRepository;
    private final SprintRepository sprintRepository;
    private final IssueRepository issueRepository;
    private final SprintIssueSnapshotRepository sprintIssueSnapshotRepository;
    private final Clock clock;

    @Override
    public ProjectSprintComparisonDTO compareProjectSprints(Integer projectId, LocalDate from, LocalDate to) {
        if (projectId == null) {
            throw new NullIdentifierException();
        }
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidDateRangeException();
        }

        Project project = projectRepository.findById(projectId)
                .orElseThrow(ProjectNotFoundException::new);

        List<Sprint> filteredSprints = sprintRepository.findAllByProjectId(projectId).stream()
                .filter(sprint -> matchesDateRange(sprint, from, to))
                .sorted(SPRINT_ORDER)
                .toList();

        if (filteredSprints.isEmpty()) {
            return ProjectSprintComparisonDTO.builder()
                    .projectId(project.getId())
                    .projectName(project.getName())
                    .from(from)
                    .to(to)
                    .sprints(List.of())
                    .build();
        }

        List<Integer> doneSprintIds = filteredSprints.stream()
                .filter(sprint -> Boolean.TRUE.equals(sprint.getIsDone()))
                .map(Sprint::getId)
                .toList();

        List<Integer> openSprintIds = filteredSprints.stream()
                .filter(sprint -> !Boolean.TRUE.equals(sprint.getIsDone()))
                .map(Sprint::getId)
                .toList();

        Map<Integer, List<SprintIssueSnapshot>> snapshotsBySprintId = doneSprintIds.isEmpty()
                ? Map.of()
                : sprintIssueSnapshotRepository.findAllBySprintIdIn(doneSprintIds).stream()
                .collect(Collectors.groupingBy(SprintIssueSnapshot::getSprintId));

        Map<Integer, List<Issue>> issuesBySprintId = openSprintIds.isEmpty()
                ? Map.of()
                : issueRepository.findAllBySprintIdInWithStatus(openSprintIds).stream()
                .collect(Collectors.groupingBy(issue -> issue.getSprint().getId()));

        List<SprintComparisonItemDTO> comparisonItems = filteredSprints.stream()
                .map(sprint -> buildComparisonItem(project.getId(), sprint, snapshotsBySprintId, issuesBySprintId))
                .toList();

        return ProjectSprintComparisonDTO.builder()
                .projectId(project.getId())
                .projectName(project.getName())
                .from(from)
                .to(to)
                .sprints(comparisonItems)
                .build();
    }

    private SprintComparisonItemDTO buildComparisonItem(
            Integer projectId,
            Sprint sprint,
            Map<Integer, List<SprintIssueSnapshot>> snapshotsBySprintId,
            Map<Integer, List<Issue>> issuesBySprintId
    ) {
        if (Boolean.TRUE.equals(sprint.getIsDone())) {
            List<SprintIssueSnapshot> snapshots = snapshotsBySprintId.getOrDefault(sprint.getId(), List.of());
            if (snapshots.isEmpty() && sprint.getFinalSnapshotRecordedAt() == null) {
                throw new SprintSnapshotNotFoundException();
            }

            int completedIssues = (int) snapshots.stream()
                    .filter(snapshot -> Boolean.TRUE.equals(snapshot.getCompleted()))
                    .count();
            int uncompletedIssues = snapshots.size() - completedIssues;
            int velocity = snapshots.stream()
                    .filter(snapshot -> Boolean.TRUE.equals(snapshot.getCompleted()))
                    .mapToInt(snapshot -> safeEstimation(snapshot.getEstimation()))
                    .sum();
            int uncompletedEstimateSum = snapshots.stream()
                    .filter(snapshot -> !Boolean.TRUE.equals(snapshot.getCompleted()))
                    .mapToInt(snapshot -> safeEstimation(snapshot.getEstimation()))
                    .sum();

            return buildItemDTO(projectId, sprint, snapshots.size(), completedIssues, uncompletedIssues, velocity, uncompletedEstimateSum);
        }

        List<Issue> issues = issuesBySprintId.getOrDefault(sprint.getId(), List.of());
        int completedIssues = (int) issues.stream()
                .filter(this::isDoneIssue)
                .count();
        int uncompletedIssues = issues.size() - completedIssues;
        int velocity = issues.stream()
                .filter(this::isDoneIssue)
                .mapToInt(issue -> safeEstimation(issue.getEstimation()))
                .sum();
        int uncompletedEstimateSum = issues.stream()
                .filter(issue -> !isDoneIssue(issue))
                .mapToInt(issue -> safeEstimation(issue.getEstimation()))
                .sum();

        return buildItemDTO(projectId, sprint, issues.size(), completedIssues, uncompletedIssues, velocity, uncompletedEstimateSum);
    }

    private SprintComparisonItemDTO buildItemDTO(
            Integer projectId,
            Sprint sprint,
            int totalIssues,
            int completedIssues,
            int uncompletedIssues,
            int velocity,
            int uncompletedEstimateSum
    ) {
        return SprintComparisonItemDTO.builder()
                .projectId(projectId)
                .sprintId(sprint.getId())
                .sprintName(sprint.getName())
                .startDate(sprint.getStartDate())
                .endDate(sprint.getEndDate())
                .active(sprint.getActive())
                .isDone(sprint.getIsDone())
                .totalIssues(totalIssues)
                .completedIssues(completedIssues)
                .uncompletedIssues(uncompletedIssues)
                .velocity(velocity)
                .uncompletedEstimateSum(uncompletedEstimateSum)
                .estimationUnit(ESTIMATION_UNIT)
                .build();
    }

    private boolean matchesDateRange(Sprint sprint, LocalDate from, LocalDate to) {
        if (from == null && to == null) {
            return true;
        }
        if (sprint.getStartDate() == null) {
            return false;
        }

        LocalDate sprintStart = toUtcDate(sprint.getStartDate());
        LocalDate sprintEnd;
        if (sprint.getEndDate() != null) {
            sprintEnd = toUtcDate(sprint.getEndDate());
        } else if (Boolean.TRUE.equals(sprint.getActive())) {
            LocalDate todayUtc = LocalDate.now(clock.withZone(ZoneOffset.UTC));
            sprintEnd = todayUtc.isBefore(sprintStart) ? sprintStart : todayUtc;
        } else {
            sprintEnd = sprintStart;
        }

        boolean matchesFrom = from == null || !sprintEnd.isBefore(from);
        boolean matchesTo = to == null || !sprintStart.isAfter(to);
        return matchesFrom && matchesTo;
    }

    private LocalDate toUtcDate(ZonedDateTime dateTime) {
        return dateTime.withZoneSameInstant(ZoneOffset.UTC).toLocalDate();
    }

    private boolean isDoneIssue(Issue issue) {
        return issue.getIssueStatus() != null && DONE.getStatusID().equals(issue.getIssueStatus().getId());
    }

    private int safeEstimation(Integer estimation) {
        return estimation == null ? 0 : estimation;
    }
}