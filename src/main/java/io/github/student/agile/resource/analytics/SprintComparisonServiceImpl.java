package io.github.student.agile.resource.analytics;

import io.github.student.agile.exception.definition.InvalidRequestException;
import io.github.student.agile.exception.definition.NullIdentifierException;
import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.dto.analytics.SprintComparisonRowDTO;
import io.github.student.agile.resource.dto.analytics.SprintMetrics;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toList;

/**
 * Builds the project sprint comparison with a constant number of queries, independent of the number
 * of sprints and issues:
 * <ul>
 *     <li>project existence,</li>
 *     <li>the started sprints of the project, filtered in memory by {@link SprintDateRange},</li>
 *     <li>the events of all included sprints (one query; events keep only the issue id, so no {@code Issue} entity is loaded),</li>
 *     <li>only when some sprints have no history: status and estimation of their current issues (one projection query).</li>
 * </ul>
 * The metrics of each sprint are calculated by {@link SprintMetricsCalculator}; rows are ordered by
 * {@link SprintComparisonOrder#OLDEST_FIRST}.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SprintComparisonServiceImpl implements SprintComparisonService {

    private final ProjectRepository projectRepository;
    private final SprintRepository sprintRepository;
    private final SprintIssueEventRepository eventRepository;
    private final IssueRepository issueRepository;
    private final SprintMetricsCalculator metricsCalculator;

    /**
     * {@inheritDoc}
     *
     * <p>Only started sprints (active and finished) are returned; a sprint that has not been started is never
     * included. With {@code from} or {@code to} only the sprints overlapping the range are returned
     * ({@link SprintDateRange}); they are filtered before their events are loaded and their metrics calculated.</p>
     *
     * <p>Validation order: {@code projectId}, then the date range, then the project existence.</p>
     *
     * @throws NullIdentifierException   when {@code projectId} is {@code null}
     * @throws InvalidRequestException   when {@code from} is after {@code to}
     * @throws ResourceNotFoundException when the project does not exist
     */
    @Override
    public List<SprintComparisonRowDTO> getProjectSprints(Integer projectId, LocalDate from, LocalDate to) {
        if (projectId == null) {
            throw new NullIdentifierException();
        }
        SprintDateRange range = SprintDateRange.of(from, to);
        if (!projectRepository.existsById(projectId)) {
            throw new ResourceNotFoundException(PROJECT_DOES_NOT_EXISTS);
        }

        // A sprint that has not been started has no results to compare, so it is never included
        // Filtered before loading the events, so the metrics of excluded sprints are never calculated
        List<Sprint> sprints = sprintRepository.findAllByProjectIdAndStartedAtIsNotNull(projectId).stream()
                .filter(range::includes)
                .sorted(SprintComparisonOrder.OLDEST_FIRST)
                .toList();
        if (sprints.isEmpty()) {
            return List.of();
        }

        List<Integer> sprintIds = sprints.stream().map(Sprint::getId).toList();
        Map<Integer, List<SprintIssueEvent>> eventsBySprint = eventRepository
                .findAllBySprintIdInOrderBySprintIdAscOccurredAtAscIdAsc(sprintIds).stream()
                // groupingBy keeps the chronological order of the events within each sprint
                .collect(groupingBy(event -> event.getSprint().getId()));

        Map<Integer, List<SprintIssueState>> issuesBySprint = loadCurrentIssuesOfSprintsWithoutHistory(
                sprintIds, eventsBySprint);

        return sprints.stream()
                .map(sprint -> toRow(projectId, sprint, metricsCalculator.calculate(sprint,
                        issuesBySprint.getOrDefault(sprint.getId(), List.of()),
                        eventsBySprint.getOrDefault(sprint.getId(), List.of()))))
                .toList();
    }

    /**
     * With history the calculator replays the events only, so the current issues are loaded (in one query)
     * only for the sprints whose start was not recorded, and not at all when every sprint has history.
     */
    private Map<Integer, List<SprintIssueState>> loadCurrentIssuesOfSprintsWithoutHistory(
            List<Integer> sprintIds, Map<Integer, List<SprintIssueEvent>> eventsBySprint) {

        Predicate<Integer> hasHistory = sprintId ->
                SprintHistory.isStartRecorded(eventsBySprint.getOrDefault(sprintId, List.of()));
        List<Integer> sprintsWithoutHistory = sprintIds.stream().filter(hasHistory.negate()).toList();
        if (sprintsWithoutHistory.isEmpty()) {
            return Map.of();
        }
        return issueRepository.findStatesBySprintIdIn(sprintsWithoutHistory).stream()
                .collect(groupingBy(SprintIssueStateRow::sprintId, mapping(SprintIssueStateRow::toState, toList())));
    }

    private static SprintComparisonRowDTO toRow(Integer projectId, Sprint sprint, SprintMetrics metrics) {
        return SprintComparisonRowDTO.builder()
                .projectId(projectId)
                .sprintId(sprint.getId())
                .sprintName(sprint.getName())
                .startDate(sprint.getStartedAt())
                .endDate(sprint.getEndDate())
                .completedIssueCount(metrics.completedIssueCount())
                .uncompletedIssueCount(metrics.uncompletedIssueCount())
                .velocity(metrics.velocity())
                .build();
    }
}
