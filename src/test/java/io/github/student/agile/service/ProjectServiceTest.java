package io.github.student.agile.service;

import io.github.student.agile.builder.ProjectBuilder;
import io.github.student.agile.builder.UserBuilder;
import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.exception.definition.BusinessRuleException;
import io.github.student.agile.exception.definition.ForbiddenOperationException;
import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.resource.domain.Backlog;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.dto.ProjectDTO;
import io.github.student.agile.resource.dto.ProjectDetailsDTO;
import io.github.student.agile.resource.dto.UserDTO;
import io.github.student.agile.resource.repository.BacklogRepository;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.ProjectService;
import io.github.student.agile.resource.service.UserService;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.apache.commons.lang3.RandomStringUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static io.github.student.agile.builder.ProjectBuilder.PROJECT_GOAL;
import static io.github.student.agile.builder.ProjectBuilder.createAnotherProject;
import static io.github.student.agile.builder.ProjectBuilder.createProject;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.UserBuilder.CURRENT_USER_UUID;
import static io.github.student.agile.builder.UserBuilder.SECOND_USER_EMAIL;
import static io.github.student.agile.builder.UserBuilder.SECOND_USER_UUID;
import static io.github.student.agile.builder.UserBuilder.prepareAnotherUserMock;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ACTION_NOT_ALLOWED;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_NAME_NOT_UNIQUE;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.SCOPE_AT_START;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.USERS_NUMBER_EXCEEDED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SpringBootTest(classes = TestConfiguration.class)
@Transactional
public class ProjectServiceTest {

    private static final int PROJECT_MAX_COLLABORATORS = 10;

    @Autowired
    private ProjectService projectService;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private IssueRepository issueRepository;

    @Autowired
    private BacklogRepository backlogRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private SprintIssueEventRepository sprintIssueEventRepository;

    @Autowired
    private EntityManager entityManager;

    @MockBean
    private UserService userService;

    @BeforeEach
    public void setUp() {
        when(userService.getCurrentLoggedUser()).thenReturn(UserBuilder.createCurrentLoggedInUser());
    }

    @Test
    public void getAllProjectsTest() {

        //given
        ProjectDTO exampleProject = createProject();
        long expectedProjectsAmount = 3;
        List<ProjectDTO> projects = new ArrayList<>(Collections.nCopies(3, exampleProject));

        //when
        int nameLength = 10;
        projects.forEach(pro -> {
            pro.setName(RandomStringUtils.random(nameLength));
            projectService.createProject(pro);
        });
        long actualProjectsAmount = projectRepository.count();

        //then
        assertEquals(expectedProjectsAmount, actualProjectsAmount);
    }

    @Test
    public void createProject_happyPathTest() {

        //given
        ProjectDTO expected = createProject();
        long expectedProjectAmount = projectRepository.count() + 1;

        //when
        ProjectDTO actual = projectService.createProject(expected);
        long actualProjectsAmount = projectRepository.count();

        //then
        assertNotNull(actual.getProjectID());
        assertEquals(expected.getName(), actual.getName());
        assertEquals(expected.getDescription(), actual.getDescription());
        assertEquals(expectedProjectAmount, actualProjectsAmount);
    }

    @Test
    public void createProject_throwsNotUniqueProjectNameExceptionTest() {

        //given
        ProjectDTO duplicatedProjectName = createProject();

        //when
        projectService.createProject(duplicatedProjectName);
        Exception exception = assertThrows(BusinessRuleException.class, () -> projectService.createProject(duplicatedProjectName));

        //then
        assertEquals(PROJECT_NAME_NOT_UNIQUE, exception.getMessage());
    }

    @Test
    public void deleteProject_happyPathTest() {

        //given
        ProjectDTO project = createProject();

        //when
        ProjectDTO projectToBeDeleted = projectService.createProject(project);
        long expectedProjectsAmount = projectRepository.count() - 1;
        projectService.deleteProject(projectToBeDeleted.getProjectID());
        long actualProjectsAmount = projectRepository.count();

        //then
        assertEquals(expectedProjectsAmount, actualProjectsAmount);
    }

    @Test
    public void deleteProject_containingIssuesTest() {

        //given
        Project project = ProjectBuilder.createProjectEntity();
        projectRepository.save(project);

        Issue issue = Issue.builder()
                .name("Test name")
                .build();
        issueRepository.save(issue);

        Backlog backlog = project.getBacklog();
        backlog.setIssues(new HashSet<>(Set.of(issue)));
        backlogRepository.save(backlog);

        long expectedIssuesAmount = 0;

        //when
        projectService.deleteProject(project.getId());
        long actualIssuesAmount = issueRepository.count();

        //then
        assertEquals(expectedIssuesAmount, actualIssuesAmount);
    }

    @Test
    public void deleteProject_withFinishedSprintHistoryDeletesEventsTest() {

        //given
        Project project = projectRepository.save(createProjectEntity());
        Sprint finishedSprint = sprintRepository.save(createFinishedSprintEntity(project, "Finished sprint"));
        SprintIssueEvent event = sprintIssueEventRepository.save(createEvent(finishedSprint));

        Project otherProject = createProjectEntity();
        otherProject.setName("Other project");
        projectRepository.save(otherProject);
        Sprint otherSprint = sprintRepository.save(createFinishedSprintEntity(otherProject, "Other finished sprint"));
        SprintIssueEvent otherEvent = sprintIssueEventRepository.save(createEvent(otherSprint));

        // write everything to the database and forget the loaded entities,
        // so the delete runs against the real database state (including foreign keys)
        entityManager.flush();
        entityManager.clear();

        //when
        projectService.deleteProject(project.getId());
        entityManager.flush();

        //then
        assertFalse(projectRepository.existsById(project.getId()));
        assertFalse(sprintRepository.existsById(finishedSprint.getId()));
        assertFalse(sprintIssueEventRepository.existsById(event.getId()));
        assertTrue(sprintIssueEventRepository.existsById(otherEvent.getId()), "events of other projects must stay");
    }

    @Test
    public void deleteProject_throwsProjectDoesNotExistExceptionTest() {

        //given
        ProjectDTO project = createProject();

        //when
        ProjectDTO createdProject = projectService.createProject(project);
        Integer notExistingProjectID = createdProject.getProjectID() + 1;
        Exception exception = assertThrows(ResourceNotFoundException.class, () -> projectService.deleteProject(notExistingProjectID));

        //then
        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    public void updateProject_happyPathTest() {

        //given
        ProjectDTO baseProject = createProject();
        ProjectDTO expectedUpdatedProject = createAnotherProject();

        //when
        Integer projectID = projectService.createProject(baseProject).getProjectID();
        expectedUpdatedProject.setProjectID(projectID);
        ProjectDTO actualUpdatedProject = projectService.updateProject(expectedUpdatedProject);

        //then
        assertEquals(expectedUpdatedProject.getProjectID(), actualUpdatedProject.getProjectID());
        assertEquals(expectedUpdatedProject.getName(), actualUpdatedProject.getName());
        assertEquals(expectedUpdatedProject.getDescription(), actualUpdatedProject.getDescription());
    }

    @Test
    public void updateProject_throwsProjectDoesNotExistsExceptionTest() {

        //given
        ProjectDTO baseProject = createProject();
        ProjectDTO updatedProject = createAnotherProject();

        //when
        Integer fakeProjectID = projectService.createProject(baseProject).getProjectID() + 1;
        updatedProject.setProjectID(fakeProjectID);
        Exception exception = assertThrows(ResourceNotFoundException.class, () -> projectService.updateProject(updatedProject));

        //then
        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    @Transactional
    public void associateUserWithProject_happyPathTest() {

        //given
        ProjectDTO project = createProject();
        String userEmail = "gallus.anonimus@test.com";
        String userUUID = UUID.randomUUID().toString();
        UserDTO userReturnedObject = new UserDTO();
        userReturnedObject.setEmail(userEmail);
        userReturnedObject.setUuid(userUUID);
        when(userService.isProjectOwner(any())).thenReturn(true);
        when(userService.getUserByEmail(userEmail)).thenReturn(userReturnedObject);

        //when
        Integer projectID = projectService.createProject(project).getProjectID();
        projectService.associateUserWithProject(userEmail, projectID);
        Project actualReturnedProject = projectRepository.getReferenceById(projectID);

        //then
        assertTrue(actualReturnedProject.getUserIDs().contains(userUUID));
    }

    @Test
    public void associateUserWithProject_throwsActionNotAllowedExceptionTest() {

        //given
        when(userService.isProjectOwner(any())).thenReturn(false);

        //when
        Exception exception = assertThrows(ForbiddenOperationException.class, () -> projectService.associateUserWithProject(null, null));

        //then
        assertEquals(ACTION_NOT_ALLOWED, exception.getMessage());
    }

    @Test
    public void associateUserWithProject_throwsProjectDoesNotExistsExceptionTest() {

        //given
        when(userService.isProjectOwner(any())).thenReturn(true);
        Integer fakeProjectID = 1;

        //when
        Exception exception = assertThrows(ResourceNotFoundException.class, () -> projectService.associateUserWithProject(null, fakeProjectID));

        //then
        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    public void deleteUserFromProject_happyPathTest() {

        //given
        when(userService.isProjectOwner(any())).thenReturn(true);
        when(userService.getUserByUUID(SECOND_USER_UUID)).thenReturn(prepareAnotherUserMock());
        Project project = prepareProjectWithTwoCollaborators();
        int expectedUsersAmount = project.getUserIDs().size() - 1;

        //when
        projectService.deleteUserFromProject(SECOND_USER_UUID, project.getId());
        int actualUsersAmount = project.getUserIDs().size();

        //then
        assertEquals(expectedUsersAmount, actualUsersAmount);
        assertTrue(project.getUserIDs().contains(CURRENT_USER_UUID));
    }

    @Test
    public void deleteUserFromProject_throwsActionNotAllowedExceptionTest() {

        //given
        when(userService.isProjectOwner(any())).thenReturn(false);

        //when
        Exception exception = assertThrows(ForbiddenOperationException.class, () -> projectService.deleteUserFromProject(null, null));

        //then
        assertEquals(ACTION_NOT_ALLOWED, exception.getMessage());
    }

    @Test
    public void deleteUserFromProject_throwsProjectDoesNotExistsExceptionTest() {

        //given
        when(userService.isProjectOwner(any())).thenReturn(true);
        Integer fakeProjectID = 1;

        //when
        Exception exception = assertThrows(ResourceNotFoundException.class, () -> projectService.deleteUserFromProject(null, fakeProjectID));

        //then
        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    public void getProjectDetails_happyPathTest() {

        //given
        Project project = prepareProjectWithTwoCollaborators();
        project.setProjectGoal(PROJECT_GOAL);
        projectRepository.save(project);
        when(userService.getUserByUUID(CURRENT_USER_UUID)).thenReturn(UserBuilder.createCurrentLoggedInUser());
        when(userService.getUserSafely(CURRENT_USER_UUID)).thenReturn(UserBuilder.createCurrentLoggedInUser());
        when(userService.getUserSafely(SECOND_USER_UUID)).thenReturn(prepareAnotherUserMock());

        //when
        ProjectDetailsDTO actual = projectService.getProjectDetails(project.getId());

        //then
        assertEquals(project.getId(), actual.getProjectID());
        assertEquals(project.getName(), actual.getName());
        assertEquals(project.getDescription(), actual.getDescription());
        assertEquals(PROJECT_GOAL, actual.getProjectGoal());
        assertEquals(CURRENT_USER_UUID, actual.getOwner().getUuid());
        assertEquals(Set.of(CURRENT_USER_UUID, SECOND_USER_UUID),
                actual.getMembers().stream().map(UserDTO::getUuid).collect(Collectors.toSet()));
    }

    @Test
    public void getProjectDetails_throwsProjectDoesNotExistsExceptionTest() {

        //given
        Integer fakeProjectID = -1;

        //when
        Exception exception = assertThrows(ResourceNotFoundException.class, () -> projectService.getProjectDetails(fakeProjectID));

        //then
        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    public void associateUserWithProject_addsLastAllowedCollaboratorTest() {

        //given
        Project project = prepareProjectWithCollaborators(PROJECT_MAX_COLLABORATORS - 1);
        when(userService.isProjectOwner(project.getId())).thenReturn(true);
        when(userService.getUserByEmail(SECOND_USER_EMAIL)).thenReturn(prepareAnotherUserMock());

        //when
        projectService.associateUserWithProject(SECOND_USER_EMAIL, project.getId());
        Project actual = projectRepository.findById(project.getId()).orElseThrow();

        //then
        assertEquals(PROJECT_MAX_COLLABORATORS, actual.getUserIDs().size());
        assertTrue(actual.getUserIDs().contains(SECOND_USER_UUID));
    }

    @Test
    public void associateUserWithProject_throwsUsersNumberExceededExceptionTest() {

        //given
        Project project = prepareProjectWithCollaborators(PROJECT_MAX_COLLABORATORS);
        when(userService.isProjectOwner(project.getId())).thenReturn(true);
        when(userService.getUserByEmail(SECOND_USER_EMAIL)).thenReturn(prepareAnotherUserMock());

        //when
        Exception exception = assertThrows(BusinessRuleException.class,
                () -> projectService.associateUserWithProject(SECOND_USER_EMAIL, project.getId()));
        Project actual = projectRepository.findById(project.getId()).orElseThrow();

        //then
        assertEquals(USERS_NUMBER_EXCEEDED, exception.getMessage());
        assertEquals(PROJECT_MAX_COLLABORATORS, actual.getUserIDs().size());
        assertFalse(actual.getUserIDs().contains(SECOND_USER_UUID));
    }

    @Test
    public void deleteUserFromAllProjects_removesUserOnlyFromHisProjectsTest() {

        //given
        Project firstProject = prepareProjectWithTwoCollaborators();
        Project secondProject = prepareProjectWithTwoCollaborators();
        Project projectWithoutUser = projectRepository.save(createProjectEntity());

        //when
        projectService.deleteUserFromAllProjects(SECOND_USER_UUID);

        //then
        assertEquals(Set.of(CURRENT_USER_UUID), projectRepository.findById(firstProject.getId()).orElseThrow().getUserIDs());
        assertEquals(Set.of(CURRENT_USER_UUID), projectRepository.findById(secondProject.getId()).orElseThrow().getUserIDs());
        assertEquals(Set.of(CURRENT_USER_UUID), projectRepository.findById(projectWithoutUser.getId()).orElseThrow().getUserIDs());
        assertTrue(projectRepository.findAllByUserIDsContains(SECOND_USER_UUID).isEmpty());
    }

    @Test
    public void deleteUserFromAllProjects_userWithoutProjectsChangesNothingTest() {

        //given
        Project project = prepareProjectWithTwoCollaborators();
        String userWithoutProjects = UUID.randomUUID().toString();

        //when
        projectService.deleteUserFromAllProjects(userWithoutProjects);

        //then
        assertEquals(Set.of(CURRENT_USER_UUID, SECOND_USER_UUID), projectRepository.findById(project.getId()).orElseThrow().getUserIDs());
    }

    private Project prepareProjectWithCollaborators(int collaboratorsAmount) {
        Project project = createProjectEntity();
        Set<String> usersAssociatedWithProject = project.getUserIDs();
        while (usersAssociatedWithProject.size() < collaboratorsAmount) {
            usersAssociatedWithProject.add(UUID.randomUUID().toString());
        }
        project.setUserIDs(usersAssociatedWithProject);
        return projectRepository.save(project);
    }

    private Project prepareProjectWithTwoCollaborators() {
        Project project = createProjectEntity();
        Set<String> usersAssociatedWithProject = project.getUserIDs();
        usersAssociatedWithProject.add(SECOND_USER_UUID);
        project.setUserIDs(usersAssociatedWithProject);
        projectRepository.save(project);
        return project;
    }

    private static Sprint createFinishedSprintEntity(Project project, String name) {
        Sprint sprint = createSprintEntity(project, Boolean.FALSE);
        sprint.setName(name);
        sprint.setIsDone(Boolean.TRUE);
        sprint.setStartedAt(ZonedDateTime.parse("2026-11-02T09:00:00Z"));
        sprint.setEndDate(ZonedDateTime.parse("2026-11-13T17:00:00Z"));
        return sprint;
    }

    private static SprintIssueEvent createEvent(Sprint sprint) {
        return SprintIssueEvent.builder()
                .sprint(sprint)
                .issueId(1)
                .eventType(SCOPE_AT_START)
                .estimation(3)
                .occurredAt(ZonedDateTime.parse("2026-11-02T09:00:00Z"))
                .build();
    }
}
