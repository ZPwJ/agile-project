package io.github.student.agile.resource.analytics;

import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueStatus;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.dto.analytics.SprintMetrics;
import io.github.student.agile.resource.dto.analytics.SprintReportDTO;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;

/**
 * Builds the sprint report with a constant number of queries, independent of the number of issues:
 * <ul>
 *     <li>the sprint,</li>
 *     <li>the events of the sprint (one query; events keep only the issue id, so no {@code Issue} entity is loaded),</li>
 *     <li>only for a sprint without history: status and estimation of the current issues (one projection query).</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SprintReportServiceImpl implements SprintReportService {

    /** Estimation unit, see section 1.2 of {@code docs/sprint-analytics.md}. */
    static final String UNIT = "STORY_POINTS";

    private final SprintRepository sprintRepository;
    private final SprintIssueEventRepository eventRepository;
    private final IssueRepository issueRepository;
    private final SprintMetricsCalculator metricsCalculator;

    @Override
    public SprintReportDTO getSprintReport(Integer sprintId) {
        Sprint sprint = sprintRepository.findById(sprintId)
                .orElseThrow(() -> new ResourceNotFoundException(SPRINT_DOES_NOT_EXISTS));

        List<SprintIssueEvent> events = eventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprintId);
        // With history the calculator replays the events only, so the current issues are not loaded at all
        List<Issue> currentIssues = SprintHistory.isStartRecorded(events)
                ? List.of()
                : toIssues(issueRepository.findStatesBySprintId(sprintId));

        SprintMetrics metrics = metricsCalculator.calculate(sprint, currentIssues, events);

        return SprintReportDTO.builder()
                .sprintId(sprint.getId())
                .sprintName(sprint.getName())
                .projectId(sprint.getProject() == null ? null : sprint.getProject().getId())
                .startDate(sprint.getStartedAt())
                .endDate(sprint.getEndDate())
                .historyAvailable(metrics.historyAvailable())
                .initialIssueCount(metrics.initialIssueCount())
                .completedIssueCount(metrics.completedIssueCount())
                .uncompletedIssueCount(metrics.uncompletedIssueCount())
                .velocity(metrics.velocity())
                .uncompletedEstimation(metrics.uncompletedEstimation())
                .unit(UNIT)
                .build();
    }

    /**
     * Detached, in-memory issues carrying only what the calculator reads (status and estimation).
     * They are never persisted.
     */
    private static List<Issue> toIssues(List<SprintIssueState> states) {
        return states.stream()
                .map(state -> Issue.builder()
                        .estimation(state.estimation())
                        .issueStatus(state.statusId() == null ? null : new IssueStatus(state.statusId(), null))
                        .build())
                .toList();
    }
}
