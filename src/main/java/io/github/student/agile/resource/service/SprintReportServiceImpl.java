package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.SprintReportDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static io.github.student.agile.resource.service.ReportUnits.STORY_POINTS;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SprintReportServiceImpl implements SprintReportService {

    private final SprintReportAccess sprintReportAccess;
    private final SprintMetricsService sprintMetricsService;

    @Override
    public SprintReportDTO getSprintReport(Integer sprintID) {
        Sprint sprint = sprintReportAccess.requireStartedSprint(sprintID);
        Project project = sprint.getProject();
        boolean completed = Boolean.TRUE.equals(sprint.getIsDone());
        SprintReportDTO.Status status = completed ? SprintReportDTO.Status.COMPLETED : SprintReportDTO.Status.ACTIVE;
        SprintMetrics metrics = sprintMetricsService.calculate(sprint);
        // A known initial count indicates that the journal contains a COMMITTED snapshot (D11).
        boolean historyAvailable = metrics.initialIssueCount() != null;
        return new SprintReportDTO(sprint.getId(), sprint.getName(), project.getId(), status,
                sprint.getStartedAt(), sprint.getEndedAt(), metrics.initialIssueCount(),
                metrics.completedIssueCount(), metrics.uncompletedIssueCount(), metrics.velocity(),
                metrics.uncompletedPoints(), STORY_POINTS, historyAvailable);
    }
}
