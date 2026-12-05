package io.github.student.agile.analytics.service;

import io.github.student.agile.analytics.dto.EstimationUnit;
import io.github.student.agile.analytics.dto.SprintReportDTO;
import io.github.student.agile.analytics.dto.SprintState;
import io.github.student.agile.analytics.exception.AnalyticsException;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.repository.SprintRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZonedDateTime;

/**
 * Sprint report (WF-1). The metrics come from {@link SprintMetricsService}, shared with the comparison and CSV.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class SprintReportServiceImpl implements SprintReportService {

    private final SprintRepository sprintRepository;
    private final ProjectAccessGuard projectAccessGuard;
    private final SprintMetricsService sprintMetricsService;

    @Override
    public SprintReportDTO getReport(Integer sprintId) {
        Sprint sprint = sprintRepository.findById(sprintId).orElseThrow(AnalyticsException::sprintNotFound);
        projectAccessGuard.ensureMember(sprint.getProject());
        SprintMetrics metrics = sprintMetricsService.calculate(sprint);

        return SprintReportDTO.builder()
                .sprintId(sprint.getId())
                .sprintName(sprint.getName())
                .projectId(sprint.getProject().getId())
                .state(SprintState.of(sprint))
                .startDate(toInstant(sprint.getStartDate()))
                .endDate(toInstant(sprint.getEndDate()))
                .unit(EstimationUnit.STORY_POINTS)
                .historyAvailable(metrics.historyAvailable())
                .initialIssueCount(metrics.initialIssueCount())
                .completedIssueCount(metrics.completedIssueCount())
                .incompleteIssueCount(metrics.incompleteIssueCount())
                .velocity(metrics.velocity())
                .incompletePoints(metrics.incompletePoints())
                .build();
    }

    private Instant toInstant(ZonedDateTime date) {
        return date == null ? null : date.toInstant();
    }
}
