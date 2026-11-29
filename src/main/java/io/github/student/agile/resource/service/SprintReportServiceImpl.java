package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.SprintReportDTO;
import io.github.student.agile.resource.repository.SprintRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SprintReportServiceImpl implements SprintReportService {

    private static final String STORY_POINTS = "STORY_POINTS";

    private final SprintRepository sprintRepository;
    private final SprintMetricsService sprintMetricsService;
    private final UserService userService;

    @Override
    public SprintReportDTO getSprintReport(Integer sprintID) {
        Sprint sprint = sprintRepository.findById(sprintID)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, SPRINT_DOES_NOT_EXISTS));
        Project project = sprint.getProject();
        checkProjectAccess(project);

        boolean completed = Boolean.TRUE.equals(sprint.getIsDone());
        if (!completed && !Boolean.TRUE.equals(sprint.getActive())) {
            throw new ResponseStatusException(CONFLICT, "The sprint has not started yet");
        }

        SprintReportDTO.Status status = completed ? SprintReportDTO.Status.COMPLETED : SprintReportDTO.Status.ACTIVE;
        SprintMetrics metrics = sprintMetricsService.calculate(sprint);
        // A known initial count indicates that the journal contains a COMMITTED snapshot (D11).
        boolean historyAvailable = metrics.initialIssueCount() != null;
        return new SprintReportDTO(sprint.getId(), sprint.getName(), project.getId(), status,
                sprint.getStartedAt(), sprint.getEndedAt(), metrics.initialIssueCount(),
                metrics.completedIssueCount(), metrics.uncompletedIssueCount(), metrics.velocity(),
                metrics.uncompletedPoints(), STORY_POINTS, historyAvailable);
    }

    private void checkProjectAccess(Project project) {
        String username = userService.getCurrentLoggedUser().getUuid();
        if (username == null || (!username.equals(project.getProjectOwner()) && !project.getUserIDs().contains(username))) {
            throw new ResponseStatusException(FORBIDDEN, "The sprint report is available to project members");
        }
    }
}
