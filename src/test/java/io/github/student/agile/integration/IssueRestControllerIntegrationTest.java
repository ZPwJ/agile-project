package io.github.student.agile.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.domain.Backlog;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.dto.request.IssueMRO;
import io.github.student.agile.resource.repository.BacklogRepository;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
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
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static io.github.student.agile.builder.IssueBuilder.OTHER_ISSUE_DESCRIPTION;
import static io.github.student.agile.builder.IssueBuilder.OTHER_ISSUE_NAME;
import static io.github.student.agile.builder.IssueBuilder.createDefaultIssue;
import static io.github.student.agile.builder.IssueBuilder.createIssueEntity;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_ESTIMATION_NEGATIVE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.TO_DO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@code /api/issue} end to end: request validation, response and the stored state.
 */
@Transactional
@EnableJpaAuditing
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = {TestConfiguration.class})
class IssueRestControllerIntegrationTest {

    private static final String ISSUE_CONTROLLER_BASE_URL = "/api/issue";
    private static final Integer STORED_ESTIMATION = 8;
    private static final String NEGATIVE_ESTIMATION_MESSAGE = "estimation: " + ISSUE_ESTIMATION_NEGATIVE;

    @Autowired
    private MockMvc mvc;

    @MockBean
    private UserService userService;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private BacklogRepository backlogRepository;

    @Autowired
    private IssueRepository issueRepository;

    @Autowired
    private IssueStatusRepository issueStatusRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private Project project;

    @BeforeEach
    void setUp() {
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
        project = createProject();
    }

    // --- POST /api/issue ---

    @Test
    @WithMockUser
    void createIssue_negativeEstimation_returns400AndSavesNothing() throws Exception {
        long issuesBefore = issueRepository.count();

        postIssue(createRequest(-1))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.error", is("Bad Request")))
                .andExpect(jsonPath("$.message", is(NEGATIVE_ESTIMATION_MESSAGE)))
                .andExpect(jsonPath("$.path", is(ISSUE_CONTROLLER_BASE_URL)));

        assertThat(issueRepository.count()).isEqualTo(issuesBefore);
        assertThat(reloadBacklog().getIssues()).isEmpty();
    }

    @Test
    @WithMockUser
    void createIssue_zeroEstimation_returns201AndSavesIssue() throws Exception {
        postIssue(createRequest(0))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.issueID", notNullValue()))
                .andExpect(jsonPath("$.estimation", is(0)));

        assertThat(reloadBacklog().getIssues()).singleElement()
                .extracting(Issue::getEstimation).isEqualTo(0);
    }

    @Test
    @WithMockUser
    void createIssue_withoutEstimation_returns201AndSavesIssue() throws Exception {
        postIssue(createRequest(null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.issueID", notNullValue()))
                .andExpect(jsonPath("$.estimation", nullValue()));

        assertThat(reloadBacklog().getIssues()).singleElement()
                .extracting(Issue::getEstimation).isNull();
    }

    // --- PUT /api/issue ---

    @Test
    @WithMockUser
    void updateIssue_negativeEstimation_returns400AndLeavesIssueUnchanged() throws Exception {
        Issue issue = createIssue(STORED_ESTIMATION);
        String nameBefore = issue.getName();
        String descriptionBefore = issue.getDescription();

        putIssue(updateRequest(issue, -1))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.error", is("Bad Request")))
                .andExpect(jsonPath("$.message", is(NEGATIVE_ESTIMATION_MESSAGE)))
                .andExpect(jsonPath("$.path", is(ISSUE_CONTROLLER_BASE_URL)));

        Issue stored = reload(issue);
        assertThat(stored.getEstimation()).isEqualTo(STORED_ESTIMATION);
        assertThat(stored.getName()).isEqualTo(nameBefore);
        assertThat(stored.getDescription()).isEqualTo(descriptionBefore);
    }

    @Test
    @WithMockUser
    void updateIssue_zeroEstimation_returns200AndUpdatesIssue() throws Exception {
        Issue issue = createIssue(STORED_ESTIMATION);

        putIssue(updateRequest(issue, 0))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.issueID", is(issue.getId())))
                .andExpect(jsonPath("$.estimation", is(0)));

        assertThat(reload(issue).getEstimation()).isEqualTo(0);
    }

    @Test
    @WithMockUser
    void updateIssue_withoutEstimation_returns200AndClearsEstimation() throws Exception {
        Issue issue = createIssue(STORED_ESTIMATION);

        putIssue(updateRequest(issue, null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.issueID", is(issue.getId())))
                .andExpect(jsonPath("$.estimation", nullValue()));

        assertThat(reload(issue).getEstimation()).isNull();
    }

    // --- requests ---

    private ResultActions postIssue(IssueMRO body) throws Exception {
        return mvc.perform(post(ISSUE_CONTROLLER_BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions putIssue(IssueMRO body) throws Exception {
        return mvc.perform(put(ISSUE_CONTROLLER_BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    /** Body of {@code POST /api/issue} for the test project. */
    private IssueMRO createRequest(Integer estimation) {
        IssueMRO request = createDefaultIssue(project.getId());
        request.setEstimation(estimation);
        return request;
    }

    /** Body of {@code PUT /api/issue}; name and description are required by {@code updateIssue}. */
    private IssueMRO updateRequest(Issue issue, Integer estimation) {
        IssueMRO request = createDefaultIssue(project.getId());
        request.setIssueID(issue.getId());
        request.setName(OTHER_ISSUE_NAME);
        request.setDescription(OTHER_ISSUE_DESCRIPTION);
        request.setEstimation(estimation);
        return request;
    }

    // --- test data ---

    private Project createProject() {
        return projectRepository.save(createProjectEntity());
    }

    /** Stores an issue in the backlog of the test project, as {@code createIssue} does. */
    private Issue createIssue(Integer estimation) {
        Issue issue = createIssueEntity();
        issue.setEstimation(estimation);
        issue.setProjectID(project.getId());
        issue.setIssueStatus(issueStatusRepository.findById(TO_DO.getStatusID()).orElseThrow());
        issueRepository.save(issue);

        Backlog backlog = project.getBacklog();
        backlog.getIssues().add(issue);
        backlogRepository.save(backlog);
        return issue;
    }

    private Issue reload(Issue issue) {
        return issueRepository.findById(issue.getId()).orElseThrow();
    }

    private Backlog reloadBacklog() {
        return projectRepository.findById(project.getId()).orElseThrow().getBacklog();
    }
}
