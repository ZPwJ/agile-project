package io.github.student.agile.service;

import io.github.student.agile.exception.definition.ProjectNotFoundException;
import io.github.student.agile.exception.definition.SprintNotFoundException;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.ProjectAccessServiceImpl;
import io.github.student.agile.resource.service.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.builder.UserBuilder.prepareAnotherUserMock;
import static java.lang.Boolean.FALSE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectAccessServiceTest {

    private static final Integer PROJECT_ID = 3;
    private static final Integer SPRINT_ID = 7;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private SprintRepository sprintRepository;

    @Mock
    private UserService userService;

    @InjectMocks
    private ProjectAccessServiceImpl projectAccessService;

    @Test
    @DisplayName("given project member, when finding accessible project, then project is returned")
    void shouldReturnProjectWhenUserIsProjectMember() {
        Project project = givenProject();
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());

        Project found = projectAccessService.findAccessibleProject(PROJECT_ID);

        assertEquals(project, found);
    }

    @Test
    @DisplayName("given user outside project, when finding accessible project, then project not found exception is thrown")
    void shouldThrowProjectNotFoundExceptionWhenUserIsNotProjectMember() {
        givenProject();
        when(userService.getCurrentLoggedUser()).thenReturn(prepareAnotherUserMock());

        assertThrows(ProjectNotFoundException.class, () -> projectAccessService.findAccessibleProject(PROJECT_ID));
    }

    @Test
    @DisplayName("given no project with given id, when finding accessible project, then project not found exception is thrown")
    void shouldThrowProjectNotFoundExceptionWhenProjectDoesNotExist() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());

        assertThrows(ProjectNotFoundException.class, () -> projectAccessService.findAccessibleProject(PROJECT_ID));
    }

    @Test
    @DisplayName("given member of sprint project, when finding accessible sprint, then sprint is returned")
    void shouldReturnSprintWhenUserIsMemberOfSprintProject() {
        Sprint sprint = givenSprint();
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());

        Sprint found = projectAccessService.findAccessibleSprint(SPRINT_ID);

        assertEquals(sprint, found);
    }

    @Test
    @DisplayName("given user outside sprint project, when finding accessible sprint, then sprint not found exception is thrown")
    void shouldThrowSprintNotFoundExceptionWhenUserIsNotMemberOfSprintProject() {
        givenSprint();
        when(userService.getCurrentLoggedUser()).thenReturn(prepareAnotherUserMock());

        assertThrows(SprintNotFoundException.class, () -> projectAccessService.findAccessibleSprint(SPRINT_ID));
    }

    @Test
    @DisplayName("given no sprint with given id, when finding accessible sprint, then sprint not found exception is thrown")
    void shouldThrowSprintNotFoundExceptionWhenSprintDoesNotExist() {
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.empty());

        assertThrows(SprintNotFoundException.class, () -> projectAccessService.findAccessibleSprint(SPRINT_ID));
    }

    private Project givenProject() {
        Project project = createProjectEntity();
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        return project;
    }

    private Sprint givenSprint() {
        Sprint sprint = createSprintEntity(createProjectEntity(), FALSE);
        when(sprintRepository.findById(SPRINT_ID)).thenReturn(Optional.of(sprint));
        return sprint;
    }
}
