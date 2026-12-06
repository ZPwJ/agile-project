package io.github.student.agile.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.integration.support.IntegrationTestData;
import io.github.student.agile.resource.domain.Backlog;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.ProjectDTO;
import io.github.student.agile.resource.dto.UserAssociationDTO;
import io.github.student.agile.resource.dto.UserDTO;
import io.github.student.agile.resource.dto.UserExcludingDTO;
import io.github.student.agile.resource.mapper.ProjectDTOMapper;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.UserService;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.HashSet;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.List;
import java.util.Set;

import static io.github.student.agile.builder.ProjectBuilder.ANOTHER_PROJECT_DESCRIPTION;
import static io.github.student.agile.builder.ProjectBuilder.ANOTHER_PROJECT_GOAL;
import static io.github.student.agile.builder.ProjectBuilder.ANOTHER_PROJECT_NAME;
import static io.github.student.agile.builder.ProjectBuilder.PROJECT_DESCRIPTION;
import static io.github.student.agile.builder.ProjectBuilder.PROJECT_GOAL;
import static io.github.student.agile.builder.ProjectBuilder.PROJECT_NAME;
import static io.github.student.agile.builder.UserBuilder.CURRENT_USER_UUID;
import static io.github.student.agile.builder.UserBuilder.SECOND_USER_UUID;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.builder.UserBuilder.prepareAnotherUserMock;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ACTION_NOT_ALLOWED;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_NAME_NOT_UNIQUE;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.UNEXPECTED_ERROR;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.USERS_NUMBER_EXCEEDED;
import static io.github.student.agile.integration.support.ApiErrorExpectations.expectApiError;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.SCOPE_AT_START;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@code /api/scrum-project} end to end.
 *
 * <p>{@code @PreAuthorize("hasRole('sm')")} on the modifying endpoints is not active here: security is not loaded,
 * so roles in {@code @WithMockUser} are informative only and 401/403 from roles are not tested
 * (docs/sprint-analytics.md, 8.5). 403 from the owner check in {@code ProjectService} is tested.</p>
 */
@Transactional
@EnableJpaAuditing
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Import(IntegrationTestData.class)
@EnableAutoConfiguration(exclude= SecurityAutoConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = {TestConfiguration.class})
public class ProjectRestControllerIntegrationTest {

    private static final String PROJECT_CONTROLLER_BASE_URL = "/api/scrum-project";
    private static final Integer NON_EXISTING_ID = 999_999;
    private static final int PROJECT_MAX_COLLABORATORS = 10;

    @Autowired
    private MockMvc mvc;

    @MockBean
    private UserService userService;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectDTOMapper projectDTOMapper;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private SprintIssueEventRepository eventRepository;

    @Autowired
    private IntegrationTestData data;

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {

        objectMapper = new ObjectMapper();
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
    }

    @Test
    @WithMockUser(username = "scrum_master", roles = "sm")
    public void createProject_returnsProjectDTOResponseAndHttpStatusCodeCreated() throws Exception {

        mvc.perform(post(PROJECT_CONTROLLER_BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createDefaultProjectCreationBody())))
                .andDo(print())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name", is(PROJECT_NAME)))
                .andExpect(jsonPath("$.description", is(PROJECT_DESCRIPTION)))
                .andExpect(jsonPath("$.projectGoal", is(PROJECT_GOAL)));

        List<Project> allProjects = projectRepository.findAll();
        assertThat(allProjects).extracting(Project::getName).containsOnly(PROJECT_NAME);
    }

    @Test
    @WithMockUser(username = "plain_user", roles = "dev")
    public void getAllProjects_returnsProjectDTOResponseAndHttpStatusCode200() throws Exception {

        String currentLoggedInUserUUID = createCurrentLoggedInUser().getUuid();
        Project project = createDefaultProject(Set.of(currentLoggedInUserUUID), currentLoggedInUserUUID);

        mvc.perform(get(PROJECT_CONTROLLER_BASE_URL)
                .contentType(MediaType.APPLICATION_JSON))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].projectID", is(project.getId())))
                .andExpect(jsonPath("$[0].name", is(project.getName())))
                .andExpect(jsonPath("$[0].description", is(project.getDescription())))
                .andExpect(jsonPath("$[0].projectGoal", is(project.getProjectGoal())));
    }

    @Test
    @WithMockUser(value = "scrum_master", roles = "sm")
    public void updateProject_returnsProjectDTOResponseAndHttpStatusCode200() throws Exception {

        String currentLoggedInUserUUID = createCurrentLoggedInUser().getUuid();
        Project project = createDefaultProject(Set.of(currentLoggedInUserUUID), currentLoggedInUserUUID);

        ProjectDTO requestBody = projectDTOMapper.map(project);
        requestBody.setName(ANOTHER_PROJECT_NAME);
        requestBody.setDescription(ANOTHER_PROJECT_DESCRIPTION);
        requestBody.setProjectGoal(ANOTHER_PROJECT_GOAL);

        mvc.perform(put(PROJECT_CONTROLLER_BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestBody)))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectID", is(project.getId())))
                .andExpect(jsonPath("$.name", is(ANOTHER_PROJECT_NAME)))
                .andExpect(jsonPath("$.description", is(ANOTHER_PROJECT_DESCRIPTION)))
                .andExpect(jsonPath("$.projectGoal", is(ANOTHER_PROJECT_GOAL)));

        List<Project> allProjects = projectRepository.findAll();
        assertThat(allProjects).extracting(Project::getName).containsOnly(ANOTHER_PROJECT_NAME);
    }

    @Test
    @WithMockUser(username = "scrum_master", roles = "sm")
    public void deleteProject_returnsProjectDTOResponseAndHttpStatusCode200() throws Exception {

        String currentLoggedInUserUUID = createCurrentLoggedInUser().getUuid();
        Project project = createDefaultProject(Set.of(currentLoggedInUserUUID), currentLoggedInUserUUID);

        mvc.perform(delete(PROJECT_CONTROLLER_BASE_URL.concat("/").concat(String.valueOf(project.getId().intValue())))
                .contentType(MediaType.APPLICATION_JSON))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectID", is(project.getId())))
                .andExpect(jsonPath("$.name", is(PROJECT_NAME)))
                .andExpect(jsonPath("$.description", is(PROJECT_DESCRIPTION)))
                .andExpect(jsonPath("$.projectGoal", is(PROJECT_GOAL)));

        List<Project> allProjects = projectRepository.findAll();
        assertThat(allProjects).isEmpty();
    }

    @Test
    @WithMockUser(username = "scrum_master", roles = "sm")
    public void associateUserWithProject_returnsHttpStatusCode200() throws Exception {

        UserDTO anotherUser = prepareAnotherUserMock();
        when(userService.isProjectOwner(any())).thenReturn(Boolean.TRUE);
        when(userService.getUserByEmail(any())).thenReturn(anotherUser);

        String currentLoggedInUserUUID = createCurrentLoggedInUser().getUuid();
        Project project = createDefaultProject(Set.of(currentLoggedInUserUUID), currentLoggedInUserUUID);

        UserAssociationDTO associationRequestBody = new UserAssociationDTO();
        associationRequestBody.setEmail(anotherUser.getEmail());
        associationRequestBody.setProjectID(project.getId());

        mvc.perform(post(PROJECT_CONTROLLER_BASE_URL.concat("/user-association"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(associationRequestBody)))
                .andDo(print())
                .andExpect(status().isOk());

        assertThat(project.getUserIDs()).hasSize(2).containsOnly(currentLoggedInUserUUID, anotherUser.getUuid());
    }

    @Test
    @WithMockUser(username = "plain_user", roles = "dev")
    public void getAllProjects_returnsOnlyProjectsOfCurrentUser() throws Exception {

        Project own = createDefaultProject(Set.of(CURRENT_USER_UUID), CURRENT_USER_UUID);
        createDefaultProject(Set.of(SECOND_USER_UUID), SECOND_USER_UUID);

        mvc.perform(get(PROJECT_CONTROLLER_BASE_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].projectID", is(own.getId())));
    }

    @Test
    @WithMockUser(username = "scrum_master", roles = "sm")
    public void createProject_nameTakenByTheSameOwner_returns409AndSavesNothing() throws Exception {

        createDefaultProject(Set.of(CURRENT_USER_UUID), CURRENT_USER_UUID);

        expectApiError(mvc.perform(post(PROJECT_CONTROLLER_BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createDefaultProjectCreationBody()))),
                CONFLICT, PROJECT_NAME_NOT_UNIQUE, PROJECT_CONTROLLER_BASE_URL);

        assertThat(projectRepository.findAll()).extracting(Project::getName).containsExactly(PROJECT_NAME);
    }

    @Test
    @WithMockUser(username = "plain_user", roles = "dev")
    public void getProjectDetails_returns200WithOwnerAndMembers() throws Exception {

        UserDTO anotherUser = prepareAnotherUserMock();
        when(userService.getUserByUUID(CURRENT_USER_UUID)).thenReturn(createCurrentLoggedInUser());
        when(userService.getUserSafely(CURRENT_USER_UUID)).thenReturn(createCurrentLoggedInUser());
        when(userService.getUserSafely(SECOND_USER_UUID)).thenReturn(anotherUser);
        Project project = createDefaultProject(Set.of(CURRENT_USER_UUID, SECOND_USER_UUID), CURRENT_USER_UUID);

        mvc.perform(get(PROJECT_CONTROLLER_BASE_URL + "/{id}", project.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectID", is(project.getId())))
                .andExpect(jsonPath("$.name", is(PROJECT_NAME)))
                .andExpect(jsonPath("$.description", is(PROJECT_DESCRIPTION)))
                .andExpect(jsonPath("$.projectGoal", is(PROJECT_GOAL)))
                .andExpect(jsonPath("$.owner.uuid", is(CURRENT_USER_UUID)))
                .andExpect(jsonPath("$.members[*].uuid", containsInAnyOrder(CURRENT_USER_UUID, SECOND_USER_UUID)));
    }

    @Test
    @WithMockUser(username = "plain_user", roles = "dev")
    public void getProjectDetails_nonExistingProject_returns404() throws Exception {

        expectApiError(mvc.perform(get(PROJECT_CONTROLLER_BASE_URL + "/{id}", NON_EXISTING_ID)),
                NOT_FOUND, PROJECT_DOES_NOT_EXISTS, PROJECT_CONTROLLER_BASE_URL + "/" + NON_EXISTING_ID);
    }

    @Test
    @WithMockUser(username = "plain_user", roles = "dev")
    public void getProjectDetails_nonNumericId_returns400() throws Exception {

        expectApiError(mvc.perform(get(PROJECT_CONTROLLER_BASE_URL + "/abc")),
                BAD_REQUEST, containsString("'id'"), PROJECT_CONTROLLER_BASE_URL + "/abc");
    }

    @Test
    @WithMockUser(username = "scrum_master", roles = "sm")
    public void updateProject_nonExistingProject_returns404() throws Exception {

        ProjectDTO requestBody = createDefaultProjectCreationBody();
        requestBody.setProjectID(NON_EXISTING_ID);

        expectApiError(mvc.perform(put(PROJECT_CONTROLLER_BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestBody))),
                NOT_FOUND, PROJECT_DOES_NOT_EXISTS, PROJECT_CONTROLLER_BASE_URL);
    }

    /** BUG (candidate issue): a request without projectID is invalid input, expected 400 instead of 500. */
    @Test
    @WithMockUser(username = "scrum_master", roles = "sm")
    public void updateProject_withoutProjectID_currentlyReturns500() throws Exception {

        expectApiError(mvc.perform(put(PROJECT_CONTROLLER_BASE_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createDefaultProjectCreationBody()))),
                INTERNAL_SERVER_ERROR, UNEXPECTED_ERROR, PROJECT_CONTROLLER_BASE_URL);
    }

    @Test
    @WithMockUser(username = "scrum_master", roles = "sm")
    public void deleteProject_withSprintAndHistory_deletesThemToo() throws Exception {

        Project project = createDefaultProject(Set.of(CURRENT_USER_UUID), CURRENT_USER_UUID);
        Sprint sprint = data.finishedSprint(project, "Sprint 1");
        Issue issue = data.backlogIssue(project, DONE);
        data.event(sprint, issue, SCOPE_AT_START);
        // As in a real request: the project and its sprints are loaded from the database.
        data.flushAndClear();

        mvc.perform(delete(PROJECT_CONTROLLER_BASE_URL + "/{id}", project.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectID", is(project.getId())));

        data.flushAndClear();
        assertThat(projectRepository.findById(project.getId())).isEmpty();
        assertThat(sprintRepository.findById(sprint.getId())).isEmpty();
        assertThat(eventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId())).isEmpty();
    }

    @Test
    @WithMockUser(username = "scrum_master", roles = "sm")
    public void deleteProject_nonExistingProject_returns404() throws Exception {

        expectApiError(mvc.perform(delete(PROJECT_CONTROLLER_BASE_URL + "/{id}", NON_EXISTING_ID)),
                NOT_FOUND, PROJECT_DOES_NOT_EXISTS, PROJECT_CONTROLLER_BASE_URL + "/" + NON_EXISTING_ID);
    }

    @Test
    @WithMockUser(username = "scrum_master", roles = "sm")
    public void associateUserWithProject_notProjectOwner_returns403AndKeepsMembers() throws Exception {

        when(userService.isProjectOwner(any())).thenReturn(Boolean.FALSE);
        Project project = createDefaultProject(Set.of(CURRENT_USER_UUID), CURRENT_USER_UUID);

        expectApiError(postAssociation(associationRequest(project.getId())),
                FORBIDDEN, ACTION_NOT_ALLOWED, PROJECT_CONTROLLER_BASE_URL + "/user-association");

        assertThat(project.getUserIDs()).containsOnly(CURRENT_USER_UUID);
    }

    @Test
    @WithMockUser(username = "scrum_master", roles = "sm")
    public void associateUserWithProject_projectFull_returns409AndKeepsMembers() throws Exception {

        when(userService.isProjectOwner(any())).thenReturn(Boolean.TRUE);
        when(userService.getUserByEmail(any())).thenReturn(prepareAnotherUserMock());
        Set<String> members = IntStream.range(0, PROJECT_MAX_COLLABORATORS)
                .mapToObj(i -> "member-" + i)
                .collect(Collectors.toSet());
        Project project = createDefaultProject(members, CURRENT_USER_UUID);

        expectApiError(postAssociation(associationRequest(project.getId())),
                CONFLICT, USERS_NUMBER_EXCEEDED, PROJECT_CONTROLLER_BASE_URL + "/user-association");

        assertThat(project.getUserIDs()).hasSize(PROJECT_MAX_COLLABORATORS).doesNotContain(SECOND_USER_UUID);
    }

    @Test
    @WithMockUser(username = "scrum_master", roles = "sm")
    public void associateUserWithProject_nonExistingProject_returns404() throws Exception {

        when(userService.isProjectOwner(any())).thenReturn(Boolean.TRUE);

        expectApiError(postAssociation(associationRequest(NON_EXISTING_ID)),
                NOT_FOUND, PROJECT_DOES_NOT_EXISTS, PROJECT_CONTROLLER_BASE_URL + "/user-association");
    }

    @Test
    @WithMockUser(username = "scrum_master", roles = "sm")
    public void deleteUserFromProject_returns200AndRemovesMember() throws Exception {

        when(userService.isProjectOwner(any())).thenReturn(Boolean.TRUE);
        when(userService.getUserByUUID(SECOND_USER_UUID)).thenReturn(prepareAnotherUserMock());
        Project project = createDefaultProject(Set.of(CURRENT_USER_UUID, SECOND_USER_UUID), CURRENT_USER_UUID);

        deleteMember(exclusionRequest(project.getId()))
                .andExpect(status().isOk());

        data.flushAndClear();
        assertThat(projectRepository.findById(project.getId()).orElseThrow().getUserIDs())
                .containsOnly(CURRENT_USER_UUID);
    }

    @Test
    @WithMockUser(username = "scrum_master", roles = "sm")
    public void deleteUserFromProject_notProjectOwner_returns403AndKeepsMembers() throws Exception {

        when(userService.isProjectOwner(any())).thenReturn(Boolean.FALSE);
        Project project = createDefaultProject(Set.of(CURRENT_USER_UUID, SECOND_USER_UUID), CURRENT_USER_UUID);

        expectApiError(deleteMember(exclusionRequest(project.getId())),
                FORBIDDEN, ACTION_NOT_ALLOWED, PROJECT_CONTROLLER_BASE_URL + "/delete-user");

        assertThat(project.getUserIDs()).containsOnly(CURRENT_USER_UUID, SECOND_USER_UUID);
    }

    @Test
    @WithMockUser(username = "scrum_master", roles = "sm")
    public void deleteUserFromProject_nonExistingProject_returns404() throws Exception {

        when(userService.isProjectOwner(any())).thenReturn(Boolean.TRUE);

        expectApiError(deleteMember(exclusionRequest(NON_EXISTING_ID)),
                NOT_FOUND, PROJECT_DOES_NOT_EXISTS, PROJECT_CONTROLLER_BASE_URL + "/delete-user");
    }

    private ResultActions postAssociation(UserAssociationDTO body) throws Exception {
        return mvc.perform(post(PROJECT_CONTROLLER_BASE_URL + "/user-association")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions deleteMember(UserExcludingDTO body) throws Exception {
        return mvc.perform(delete(PROJECT_CONTROLLER_BASE_URL + "/delete-user")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private static UserAssociationDTO associationRequest(Integer projectID) {
        UserAssociationDTO request = new UserAssociationDTO();
        request.setEmail(prepareAnotherUserMock().getEmail());
        request.setProjectID(projectID);
        return request;
    }

    private static UserExcludingDTO exclusionRequest(Integer projectID) {
        UserExcludingDTO request = new UserExcludingDTO();
        request.setUserUUID(SECOND_USER_UUID);
        request.setProjectID(projectID);
        return request;
    }

    private ProjectDTO createDefaultProjectCreationBody() {

        return ProjectDTO.builder()
                .name(PROJECT_NAME)
                .description(PROJECT_DESCRIPTION)
                .projectGoal(PROJECT_GOAL)
                .build();
    }

    private Project createDefaultProject(Set<String> users, String ownerID) {

        Project project = Project.builder()
                .name(PROJECT_NAME)
                .description(PROJECT_DESCRIPTION)
                .projectGoal(PROJECT_GOAL)
                .sprints(new HashSet<>())
                .backlog(new Backlog())
                .userIDs(new HashSet<>(users))
                .projectOwner(ownerID)
                .build();
        return projectRepository.save(project);
    }
}
