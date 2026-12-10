package io.github.student.agile.project;

import io.github.student.agile.user.UserDTO;
import io.github.student.agile.user.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static io.github.student.agile.builder.ProjectBuilder.ANOTHER_PROJECT_DESCRIPTION;
import static io.github.student.agile.builder.ProjectBuilder.ANOTHER_PROJECT_GOAL;
import static io.github.student.agile.builder.ProjectBuilder.ANOTHER_PROJECT_NAME;
import static io.github.student.agile.builder.ProjectBuilder.PROJECT_NAME;
import static io.github.student.agile.builder.ProjectBuilder.createProject;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.UserBuilder.CURRENT_USER_UUID;
import static io.github.student.agile.builder.UserBuilder.SECOND_USER_UUID;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.builder.UserBuilder.prepareAnotherUserMock;
import static io.github.student.agile.common.exception.ExceptionMessages.ACTION_NOT_ALLOWED;
import static io.github.student.agile.common.exception.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static io.github.student.agile.common.exception.ExceptionMessages.PROJECT_NAME_NOT_UNIQUE;
import static io.github.student.agile.common.exception.ExceptionMessages.USERS_NUMBER_EXCEEDED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    private static final int PROJECT_ID = 5;

    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private BacklogRepository backlogRepository;
    @Mock
    private UserService userService;

    private ProjectServiceImpl projectService;
    private Project project;

    @BeforeEach
    void setUp() {
        projectService = new ProjectServiceImpl(projectRepository, new ProjectDTOMapper(), backlogRepository, userService);
        project = createProjectEntity();
        project.setId(PROJECT_ID);
    }

    @Test
    void getProjectDetailsTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(userService.getUserByUUID(CURRENT_USER_UUID)).thenReturn(createCurrentLoggedInUser());
        when(userService.getUserSafely(CURRENT_USER_UUID)).thenReturn(createCurrentLoggedInUser());

        ProjectDetailsDTO details = projectService.getProjectDetails(PROJECT_ID);

        assertEquals(PROJECT_ID, details.getProjectID());
        assertEquals(PROJECT_NAME, details.getName());
        assertEquals(createCurrentLoggedInUser(), details.getOwner());
        assertEquals(List.of(createCurrentLoggedInUser()), details.getMembers());
    }

    @Test
    void getProjectDetails_throwsProjectDoesNotExistExceptionTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());

        Exception exception = assertThrows(RuntimeException.class, () -> projectService.getProjectDetails(PROJECT_ID));

        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    void getAllProjectsTest() {
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
        when(projectRepository.findAllByUserIDsContains(CURRENT_USER_UUID)).thenReturn(List.of(project));

        List<ProjectDTO> projects = projectService.getAllProjects();

        assertEquals(1, projects.size());
        assertEquals(PROJECT_ID, projects.get(0).getProjectID());
    }

    @Test
    void createProject_happyPathTest() {
        ProjectDTO request = createProject();
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
        when(projectRepository.existsByNameAndProjectOwner(request.getName(), CURRENT_USER_UUID)).thenReturn(false);

        ProjectDTO created = projectService.createProject(request);

        ArgumentCaptor<Project> saved = ArgumentCaptor.forClass(Project.class);
        verify(projectRepository).save(saved.capture());
        Project savedProject = saved.getValue();
        assertEquals(request.getName(), created.getName());
        assertEquals(request.getDescription(), created.getDescription());
        assertEquals(CURRENT_USER_UUID, savedProject.getProjectOwner());
        assertEquals(Set.of(CURRENT_USER_UUID), savedProject.getUserIDs());
        assertSame(savedProject, savedProject.getBacklog().getProject());
        verify(backlogRepository).save(savedProject.getBacklog());
    }

    @Test
    void createProject_throwsNotUniqueProjectNameExceptionTest() {
        ProjectDTO request = createProject();
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
        when(projectRepository.existsByNameAndProjectOwner(request.getName(), CURRENT_USER_UUID)).thenReturn(true);

        Exception exception = assertThrows(RuntimeException.class, () -> projectService.createProject(request));

        assertEquals(PROJECT_NAME_NOT_UNIQUE, exception.getMessage());
        verify(projectRepository, never()).save(any());
    }

    @Test
    void deleteProject_happyPathTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));

        ProjectDTO deleted = projectService.deleteProject(PROJECT_ID);

        assertEquals(PROJECT_ID, deleted.getProjectID());
        verify(projectRepository).deleteById(PROJECT_ID);
    }

    @Test
    void deleteProject_throwsProjectDoesNotExistExceptionTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());

        Exception exception = assertThrows(RuntimeException.class, () -> projectService.deleteProject(PROJECT_ID));

        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
        verify(projectRepository, never()).deleteById(any());
    }

    @Test
    void updateProject_happyPathTest() {
        ProjectDTO request = new ProjectDTO(PROJECT_ID, ANOTHER_PROJECT_NAME, ANOTHER_PROJECT_DESCRIPTION, ANOTHER_PROJECT_GOAL);
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));

        ProjectDTO updated = projectService.updateProject(request);

        assertEquals(request, updated);
        assertEquals(ANOTHER_PROJECT_GOAL, project.getProjectGoal());
        verify(projectRepository).save(project);
    }

    @Test
    void updateProject_throwsProjectDoesNotExistsExceptionTest() {
        ProjectDTO request = new ProjectDTO(PROJECT_ID, ANOTHER_PROJECT_NAME, ANOTHER_PROJECT_DESCRIPTION, ANOTHER_PROJECT_GOAL);
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());

        Exception exception = assertThrows(RuntimeException.class, () -> projectService.updateProject(request));

        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    void associateUserWithProject_happyPathTest() {
        String email = "gallus.anonimus@test.com";
        UserDTO user = prepareAnotherUserMock();
        when(userService.isProjectOwner(PROJECT_ID)).thenReturn(true);
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(userService.getUserByEmail(email)).thenReturn(user);

        projectService.associateUserWithProject(email, PROJECT_ID);

        assertTrue(project.getUserIDs().contains(SECOND_USER_UUID));
        verify(projectRepository).save(project);
    }

    @Test
    void associateUserWithProject_throwsUsersNumberExceededExceptionTest() {
        project.setUserIDs(IntStream.range(0, 10).mapToObj(i -> "user-" + i).collect(Collectors.toCollection(HashSet::new)));
        when(userService.isProjectOwner(PROJECT_ID)).thenReturn(true);
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(userService.getUserByEmail(any())).thenReturn(prepareAnotherUserMock());

        Exception exception = assertThrows(RuntimeException.class, () -> projectService.associateUserWithProject("x@test.com", PROJECT_ID));

        assertEquals(USERS_NUMBER_EXCEEDED, exception.getMessage());
        assertFalse(project.getUserIDs().contains(SECOND_USER_UUID));
    }

    @Test
    void associateUserWithProject_throwsActionNotAllowedExceptionTest() {
        when(userService.isProjectOwner(any())).thenReturn(false);

        Exception exception = assertThrows(RuntimeException.class, () -> projectService.associateUserWithProject(null, null));

        assertEquals(ACTION_NOT_ALLOWED, exception.getMessage());
    }

    @Test
    void associateUserWithProject_throwsProjectDoesNotExistsExceptionTest() {
        when(userService.isProjectOwner(PROJECT_ID)).thenReturn(true);
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());

        Exception exception = assertThrows(RuntimeException.class, () -> projectService.associateUserWithProject(null, PROJECT_ID));

        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    void deleteUserFromProject_happyPathTest() {
        project.getUserIDs().add(SECOND_USER_UUID);
        when(userService.isProjectOwner(PROJECT_ID)).thenReturn(true);
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(userService.getUserByUUID(SECOND_USER_UUID)).thenReturn(prepareAnotherUserMock());

        projectService.deleteUserFromProject(SECOND_USER_UUID, PROJECT_ID);

        assertEquals(Set.of(CURRENT_USER_UUID), project.getUserIDs());
        verify(projectRepository).save(project);
    }

    @Test
    void deleteUserFromProject_throwsActionNotAllowedExceptionTest() {
        when(userService.isProjectOwner(any())).thenReturn(false);

        Exception exception = assertThrows(RuntimeException.class, () -> projectService.deleteUserFromProject(null, null));

        assertEquals(ACTION_NOT_ALLOWED, exception.getMessage());
    }

    @Test
    void deleteUserFromProject_throwsProjectDoesNotExistsExceptionTest() {
        when(userService.isProjectOwner(PROJECT_ID)).thenReturn(true);
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());

        Exception exception = assertThrows(RuntimeException.class, () -> projectService.deleteUserFromProject(null, PROJECT_ID));

        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    void deleteUserFromAllProjectsTest() {
        project.getUserIDs().add(SECOND_USER_UUID);
        when(projectRepository.findAllByUserIDsContains(SECOND_USER_UUID)).thenReturn(List.of(project));

        projectService.deleteUserFromAllProjects(SECOND_USER_UUID);

        assertEquals(Set.of(CURRENT_USER_UUID), project.getUserIDs());
        verify(projectRepository).save(project);
    }

    @Test
    void deleteUserFromAllProjects_noProjectsTest() {
        when(projectRepository.findAllByUserIDsContains(SECOND_USER_UUID)).thenReturn(List.of());

        projectService.deleteUserFromAllProjects(SECOND_USER_UUID);

        verify(projectRepository, never()).save(any());
    }
}
