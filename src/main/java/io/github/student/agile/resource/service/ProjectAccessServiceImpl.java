package io.github.student.agile.resource.service;

import io.github.student.agile.exception.definition.IssueNotFoundException;
import io.github.student.agile.exception.definition.ProjectNotFoundException;
import io.github.student.agile.exception.definition.SprintNotFoundException;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import static java.util.Optional.ofNullable;

@Service
@RequiredArgsConstructor
public class ProjectAccessServiceImpl implements ProjectAccessService {

    private final ProjectRepository projectRepository;
    private final SprintRepository sprintRepository;
    private final IssueRepository issueRepository;
    private final UserService userService;

    @Override
    public Project findAccessibleProject(Integer projectID) {
        return projectRepository.findById(projectID)
                .filter(this::isCurrentUserMember)
                .orElseThrow(ProjectNotFoundException::new);
    }

    @Override
    public Sprint findAccessibleSprint(Integer sprintID) {
        return sprintRepository.findById(sprintID)
                .filter(sprint -> isCurrentUserMember(sprint.getProject()))
                .orElseThrow(SprintNotFoundException::new);
    }

    @Override
    public Issue findAccessibleIssue(Integer issueID) {
        return issueRepository.findById(issueID)
                .filter(issue -> isCurrentUserMemberOfProject(issue.getProjectID()))
                .orElseThrow(IssueNotFoundException::new);
    }

    private boolean isCurrentUserMemberOfProject(Integer projectID) {
        return ofNullable(projectID)
                .flatMap(projectRepository::findById)
                .filter(this::isCurrentUserMember)
                .isPresent();
    }

    private boolean isCurrentUserMember(Project project) {
        return project.getUserIDs().contains(userService.getCurrentLoggedUser().getUuid());
    }
}
