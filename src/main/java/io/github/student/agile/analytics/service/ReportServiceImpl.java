package io.github.student.agile.analytics.service;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintBacklogHistory;
import io.github.student.agile.analytics.dto.SprintReportDTO;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintHistoryRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.time.ZonedDateTime;

import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportServiceImpl implements ReportService {
    private final ProjectRepository projectRepository;
    private final SprintRepository sprintRepository;
    private final SprintHistoryRepository sprintHistoryRepository;
    private final UserService userService;

    @Override
    public List<SprintReportDTO> getSprintReports(
            Integer projectId,
            LocalDate from,
            LocalDate to
    ) {
        validateDateRange(from, to);

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Project does not exist"
                ));

        validateProjectMembership(project);

        return sprintRepository.findAllByProject(project)
                .stream()
                .filter(sprint -> overlapsDateRange(sprint, from, to))
                .map(this::createSprintReport)
                .toList();
    }

    private void validateDateRange(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Both from and to dates are required"
            );
        }

        if (from.isAfter(to)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The from date cannot be after the to date"
            );
        }
    }

    private void validateProjectMembership(Project project) {
        String currentUserUuid = userService.getCurrentLoggedUser().getUuid();

        Set<String> projectUsers = project.getUserIDs();

        if (projectUsers == null || !projectUsers.contains(currentUserUuid)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not a member of this project"
            );
        }
    }

    private boolean overlapsDateRange(
            Sprint sprint,
            LocalDate from,
            LocalDate to
    ) {
        if (sprint.getStartDate() == null) {
            return false;
        }

        LocalDate sprintStart = sprint.getStartDate().toLocalDate();

        if (sprintStart.isAfter(to)) {
            return false;
        }

        if (sprint.getEndDate() == null) {
            return true;
        }

        LocalDate sprintEnd = sprint.getEndDate().toLocalDate();

        return !sprintEnd.isBefore(from);
    }

    private SprintReportDTO createSprintReport(Sprint sprint) {
        Collection<Issue> issues = getIssuesForReport(sprint);

        int completedTasks = 0;
        int incompleteTasks = 0;
        int velocity = 0;

        for (Issue issue : issues) {
            if (isCompleted(issue)) {
                completedTasks++;

                if (issue.getEstimation() != null) {
                    velocity += issue.getEstimation();
                }
            } else {
                incompleteTasks++;
            }
        }

        return SprintReportDTO.builder()
                .projectId(sprint.getProject().getId())
                .sprintId(sprint.getId())
                .sprintName(sprint.getName())
                .startDate(sprint.getStartDate() == null
                        ? null
                        : sprint.getStartDate().toLocalDate())
                .endDate(sprint.getEndDate() == null
                        ? null
                        : sprint.getEndDate().toLocalDate())
                .completedTasks(completedTasks)
                .incompleteTasks(incompleteTasks)
                .velocity(velocity)
                .build();
    }

    private Collection<Issue> getIssuesForReport(Sprint sprint) {
        if (!Boolean.TRUE.equals(sprint.getIsDone())
                || sprint.getEndDate() == null) {
            return sprint.getSprintIssues() == null
                    ? List.of()
                    : sprint.getSprintIssues();
        }

        ZonedDateTime sprintEnd = sprint.getEndDate();

        Map<Integer, Issue> issuesAtSprintEnd = new LinkedHashMap<>();

        List<SprintBacklogHistory> historyEntries =
                sprintHistoryRepository.findAllBySprintId(sprint.getId());

        for (SprintBacklogHistory history : historyEntries) {
            if (history.getStartDate() == null || history.getIssue() == null) {
                continue;
            }

            boolean startedBeforeOrAtEnd =
                    !history.getStartDate().isAfter(sprintEnd);

            boolean notRemovedBeforeEnd =
                    history.getEndDate() == null
                            || !history.getEndDate().isBefore(sprintEnd);

            if (startedBeforeOrAtEnd && notRemovedBeforeEnd) {
                Issue issue = history.getIssue();
                issuesAtSprintEnd.put(issue.getId(), issue);
            }
        }

        return issuesAtSprintEnd.values();
    }

    private boolean isCompleted(Issue issue) {
        return issue.getIssueStatus() != null
                && DONE.getStatusID().equals(issue.getIssueStatus().getId());
    }

    private record LocalDateTimeHolder(
            java.time.ZonedDateTime dateTime
    ) {
    }
}
