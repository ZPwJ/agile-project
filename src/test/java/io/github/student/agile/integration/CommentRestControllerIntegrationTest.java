package io.github.student.agile.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.integration.support.IntegrationTestData;
import io.github.student.agile.resource.domain.Comment;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.dto.request.CommentMRO;
import io.github.student.agile.resource.repository.CommentRepository;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.service.UserService;
import jakarta.transaction.Transactional;
import jakarta.validation.ConstraintViolationException;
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

import static io.github.student.agile.builder.CommentBuilder.ANOTHER_COMMENT_BODY;
import static io.github.student.agile.builder.CommentBuilder.DEFAULT_COMMENT_BODY;
import static io.github.student.agile.builder.CommentBuilder.createCommentMROWithCommentID;
import static io.github.student.agile.builder.CommentBuilder.createDefaultCommentMRO;
import static io.github.student.agile.builder.UserBuilder.CURRENT_USER_UUID;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.builder.UserBuilder.prepareAnotherUserMock;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.COMMENT_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.FORBIDDEN_COMMENT_ACCESS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.UNEXPECTED_ERROR;
import static io.github.student.agile.integration.support.ApiErrorExpectations.expectApiError;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.TO_DO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@code /api/comment} end to end, including the rule that only the author may edit or delete a comment.
 *
 * <p>The author ({@code createdBy}) is set explicitly: {@code AuditAwareImpl} lives in {@code config} and is not
 * loaded by {@code TestConfiguration}. "Another user" is simulated by the {@code UserService} mock returning
 * a different current user. Security is not loaded, so 401/403 from roles are not tested here.</p>
 */
@Transactional
@EnableJpaAuditing
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@Import(IntegrationTestData.class)
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = {TestConfiguration.class})
class CommentRestControllerIntegrationTest {

    private static final String BASE_URL = "/api/comment";
    private static final Integer NON_EXISTING_ID = 999_999;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private IntegrationTestData data;

    @Autowired
    private CommentRepository commentRepository;

    @Autowired
    private IssueRepository issueRepository;

    @MockBean
    private UserService userService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private Issue issue;

    @BeforeEach
    void setUp() {
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
        issue = data.backlogIssue(data.project(), TO_DO);
    }

    // --- POST /api/comment ---

    @Test
    @WithMockUser(roles = "dev")
    void addComment_returns200WithAuthorAndAddsCommentToIssue() throws Exception {
        postComment(createDefaultCommentMRO(issue.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.commentID", notNullValue()))
                .andExpect(jsonPath("$.body", is(DEFAULT_COMMENT_BODY)))
                .andExpect(jsonPath("$.author.uuid", is(CURRENT_USER_UUID)));

        data.flushAndClear();
        assertThat(reload(issue).getComments()).extracting(Comment::getBody).containsExactly(DEFAULT_COMMENT_BODY);
    }

    @Test
    @WithMockUser(roles = "dev")
    void addComment_nonExistingIssue_returns404AndSavesNothing() throws Exception {
        long commentsBefore = commentRepository.count();

        expectApiError(postComment(createDefaultCommentMRO(NON_EXISTING_ID)),
                NOT_FOUND, ISSUE_DOES_NOT_EXISTS, BASE_URL);

        assertThat(commentRepository.count()).isEqualTo(commentsBefore);
    }

    /** BUG (candidate issue): a request without issueID is invalid input, expected 400 instead of 500. */
    @Test
    @WithMockUser(roles = "dev")
    void addComment_withoutIssueID_currentlyReturns500() throws Exception {
        expectApiError(postComment(createDefaultCommentMRO(null)),
                INTERNAL_SERVER_ERROR, UNEXPECTED_ERROR, BASE_URL);
    }

    /**
     * BUG (candidate issue): an empty comment body is not validated by the service; only Hibernate rejects the row
     * ({@code @NotNull Comment.body}) when it is written, which in production gives 500 instead of 400.
     * The test transaction is rolled back, so the rejection is shown by flushing explicitly.
     */
    @Test
    @WithMockUser(roles = "dev")
    void addComment_withoutBody_currentlyPassesTheServiceAndFailsOnlyWhenWritten() throws Exception {
        CommentMRO request = createDefaultCommentMRO(issue.getId());
        request.setBody(null);

        postComment(request).andExpect(status().isOk());

        assertThatThrownBy(data::flush).isInstanceOf(ConstraintViolationException.class);
    }

    // --- PUT /api/comment ---

    @Test
    @WithMockUser(roles = "dev")
    void updateComment_ownComment_returns200AndStoresNewBody() throws Exception {
        Comment comment = data.comment(issue, DEFAULT_COMMENT_BODY, CURRENT_USER_UUID);

        putComment(createCommentMROWithCommentID(issue.getId(), comment.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.commentID", is(comment.getId())))
                .andExpect(jsonPath("$.body", is(ANOTHER_COMMENT_BODY)))
                .andExpect(jsonPath("$.author.uuid", is(CURRENT_USER_UUID)));

        data.flushAndClear();
        assertThat(commentRepository.findById(comment.getId()).orElseThrow().getBody()).isEqualTo(ANOTHER_COMMENT_BODY);
    }

    @Test
    @WithMockUser(roles = "dev")
    void updateComment_commentOfAnotherUser_returns403AndKeepsBody() throws Exception {
        Comment comment = data.comment(issue, DEFAULT_COMMENT_BODY, CURRENT_USER_UUID);
        when(userService.getCurrentLoggedUser()).thenReturn(prepareAnotherUserMock());

        expectApiError(putComment(createCommentMROWithCommentID(issue.getId(), comment.getId())),
                FORBIDDEN, FORBIDDEN_COMMENT_ACCESS, BASE_URL);

        data.flushAndClear();
        assertThat(commentRepository.findById(comment.getId()).orElseThrow().getBody()).isEqualTo(DEFAULT_COMMENT_BODY);
    }

    @Test
    @WithMockUser(roles = "dev")
    void updateComment_nonExistingComment_returns404() throws Exception {
        expectApiError(putComment(createCommentMROWithCommentID(issue.getId(), NON_EXISTING_ID)),
                NOT_FOUND, COMMENT_DOES_NOT_EXISTS, BASE_URL);
    }

    /** BUG (candidate issue): a request without commentID is invalid input, expected 400 instead of 500. */
    @Test
    @WithMockUser(roles = "dev")
    void updateComment_withoutCommentID_currentlyReturns500() throws Exception {
        expectApiError(putComment(createCommentMROWithCommentID(issue.getId(), null)),
                INTERNAL_SERVER_ERROR, UNEXPECTED_ERROR, BASE_URL);
    }

    // --- DELETE /api/comment/{id} ---

    @Test
    @WithMockUser(roles = "dev")
    void deleteComment_ownComment_returns200AndRemovesItFromIssue() throws Exception {
        Comment comment = data.comment(issue, DEFAULT_COMMENT_BODY, CURRENT_USER_UUID);

        mvc.perform(delete(BASE_URL + "/{id}", comment.getId()))
                .andExpect(status().isOk());

        data.flushAndClear();
        assertThat(commentRepository.findById(comment.getId())).isEmpty();
        assertThat(reload(issue).getComments()).isEmpty();
    }

    @Test
    @WithMockUser(roles = "dev")
    void deleteComment_commentOfAnotherUser_returns403AndKeepsComment() throws Exception {
        Comment comment = data.comment(issue, DEFAULT_COMMENT_BODY, CURRENT_USER_UUID);
        when(userService.getCurrentLoggedUser()).thenReturn(prepareAnotherUserMock());

        expectApiError(mvc.perform(delete(BASE_URL + "/{id}", comment.getId())),
                FORBIDDEN, FORBIDDEN_COMMENT_ACCESS, BASE_URL + "/" + comment.getId());

        data.flushAndClear();
        assertThat(commentRepository.findById(comment.getId())).isPresent();
        assertThat(reload(issue).getComments()).extracting(Comment::getId).containsExactly(comment.getId());
    }

    @Test
    @WithMockUser(roles = "dev")
    void deleteComment_nonExistingComment_returns404() throws Exception {
        expectApiError(mvc.perform(delete(BASE_URL + "/{id}", NON_EXISTING_ID)),
                NOT_FOUND, COMMENT_DOES_NOT_EXISTS, BASE_URL + "/" + NON_EXISTING_ID);
    }

    // --- helpers ---

    private ResultActions postComment(CommentMRO body) throws Exception {
        return mvc.perform(post(BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions putComment(CommentMRO body) throws Exception {
        return mvc.perform(put(BASE_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private Issue reload(Issue issue) {
        return issueRepository.findById(issue.getId()).orElseThrow();
    }
}
