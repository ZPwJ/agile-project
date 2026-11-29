package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.dto.SprintComparisonDTO;
import io.github.student.agile.resource.dto.SprintReportDTO;
import io.github.student.agile.resource.dto.SprintSummaryDTO;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static io.github.student.agile.resource.service.ReportUnits.STORY_POINTS;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SprintComparisonServiceImpl implements SprintComparisonService {

    private final ProjectRepository projectRepository;
    private final SprintRepository sprintRepository;
    private final SprintEventReader sprintEventReader;
    private final SprintMetricsService sprintMetricsService;
    private final SprintReportAccess sprintReportAccess;

    @Override
    public SprintComparisonDTO compare(Integer projectID) {
        Project project = projectRepository.findById(projectID)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, PROJECT_DOES_NOT_EXISTS));
        sprintReportAccess.checkProjectAccess(project);

        List<Sprint> sprints = sprintRepository.findStartedByProjectOrdered(project);
        // One query for the events of all sprints (WNF-5). calculate(Sprint) would read them per sprint.
        Map<Integer, List<SprintIssueEvent>> eventsBySprint = sprintEventReader
                .findBySprintIDs(sprints.stream().map(Sprint::getId).toList()).stream()
                .collect(Collectors.groupingBy(SprintIssueEvent::getSprintID));

        List<SprintSummaryDTO> summaries = sprints.stream()
                .map(sprint -> summarize(sprint, eventsBySprint.getOrDefault(sprint.getId(), List.of())))
                .toList();
        return new SprintComparisonDTO(project.getId(), STORY_POINTS, summaries);
    }

    private SprintSummaryDTO summarize(Sprint sprint, List<SprintIssueEvent> events) {
        SprintReportDTO.Status status = Boolean.TRUE.equals(sprint.getIsDone())
                ? SprintReportDTO.Status.COMPLETED : SprintReportDTO.Status.ACTIVE;
        SprintMetrics metrics = sprintMetricsService.calculate(sprint, events);
        // A known initial count indicates that the journal contains a COMMITTED snapshot (D11).
        boolean historyAvailable = metrics.initialIssueCount() != null;
        return new SprintSummaryDTO(sprint.getId(), sprint.getName(), status,
                sprint.getStartedAt(), sprint.getEndedAt(), metrics.completedIssueCount(),
                metrics.uncompletedIssueCount(), metrics.velocity(), historyAvailable);
    }
}
