
package io.github.student.agile.analytics.service;

import io.github.student.agile.analytics.dto.EstimationUnit;
import io.github.student.agile.analytics.dto.SprintComparisonDTO;
import io.github.student.agile.analytics.dto.SprintComparisonItemDTO;
import io.github.student.agile.analytics.dto.SprintState;
import io.github.student.agile.analytics.exception.AnalyticsException;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;

/**
 * Sprint comparison (WF-5, WF-6).
 * Uses shared sprint metrics, stable sprint ordering
 * and optional date range filtering in UTC.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class SprintComparisonServiceImpl implements SprintComparisonService {

    private final ProjectRepository projectRepository;
    private final SprintRepository sprintRepository;
    private final ProjectAccessGuard projectAccessGuard;
    private final SprintMetricsService sprintMetricsService;
    private final Clock clock;

    @Override
    public SprintComparisonDTO compare(
            Integer projectId, LocalDate from, LocalDate to) {

        Project project = projectRepository.findById(projectId)
                .orElseThrow(AnalyticsException::projectNotFound);

        projectAccessGuard.ensureMember(project);
        if (from != null && to != null && from.isAfter(to)) {
            throw AnalyticsException.invalidDateRange();
        }
        List<Sprint> sprints =
                sprintRepository.findAllByProjectIdOrdered(projectId);

        sprints = filterByDateRange(sprints, from, to);

        Map<Integer, SprintMetrics> metricsBySprint =
                sprintMetricsService.calculate(sprints);

        List<SprintComparisonItemDTO> items = sprints.stream()
                .map(sprint -> toComparisonItem(
                        sprint, metricsBySprint.get(sprint.getId())))
                .toList();

        return SprintComparisonDTO.builder()
                .projectId(projectId)
                .unit(EstimationUnit.STORY_POINTS)
                .from(from)
                .to(to)
                .sprints(items)
                .build();
    }

    private List<Sprint> filterByDateRange(
            List<Sprint> sprints, LocalDate from, LocalDate to) {

        if (from == null && to == null) {
            return sprints;
        }

        LocalDate today = LocalDate.now(
                clock.withZone(ZoneOffset.UTC));

        return sprints.stream()
                .filter(sprint -> matchesDateRange(
                        sprint, from, to, today))
                .toList();
    }

    private boolean matchesDateRange(
            Sprint sprint,
            LocalDate from,
            LocalDate to,
            LocalDate today) {

        SprintState state = SprintState.of(sprint);

        if (state == SprintState.PLANNED) {
            return false;
        }

        LocalDate startDate = toUtcDate(sprint.getStartDate());

        LocalDate endDate = state == SprintState.ACTIVE
                ? today
                : toUtcDate(sprint.getEndDate());

        if (to != null
                && (startDate == null || startDate.isAfter(to))) {
            return false;
        }

        if (from != null
                && (endDate == null || endDate.isBefore(from))) {
            return false;
        }

        return true;
    }

    private LocalDate toUtcDate(ZonedDateTime date) {

        return date == null
                ? null
                : date.withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDate();
    }

    private SprintComparisonItemDTO toComparisonItem(
            Sprint sprint, SprintMetrics metrics) {

        return SprintComparisonItemDTO.builder()
                .sprintId(sprint.getId())
                .sprintName(sprint.getName())
                .state(SprintState.of(sprint))
                .startDate(toInstant(sprint.getStartDate()))
                .endDate(toInstant(sprint.getEndDate()))
                .historyAvailable(metrics.historyAvailable())
                .completedIssueCount(metrics.completedIssueCount())
                .incompleteIssueCount(metrics.incompleteIssueCount())
                .velocity(metrics.velocity())
                .build();
    }

    private Instant toInstant(ZonedDateTime date) {
        return date == null ? null : date.toInstant();
    }
}
