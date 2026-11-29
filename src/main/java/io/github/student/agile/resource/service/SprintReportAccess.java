package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.repository.SprintRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Component
@RequiredArgsConstructor
public class SprintReportAccess {

    private final SprintRepository sprintRepository;
    private final UserService userService;

    Sprint requireStartedSprint(Integer sprintID) {
        Sprint sprint = sprintRepository.findById(sprintID)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, SPRINT_DOES_NOT_EXISTS));
        Project project = sprint.getProject();
        checkProjectAccess(project);

        boolean completed = Boolean.TRUE.equals(sprint.getIsDone());
        if (!completed && !Boolean.TRUE.equals(sprint.getActive())) {
            throw new ResponseStatusException(CONFLICT, "The sprint has not started yet");
        }

        return sprint;
    }

    private void checkProjectAccess(Project project) {
        String username = userService.getCurrentLoggedUser().getUuid();
        if (username == null || (!username.equals(project.getProjectOwner()) && !project.getUserIDs().contains(username))) {
            throw new ResponseStatusException(FORBIDDEN, "The sprint report is available to project members");
        }
    }
}
