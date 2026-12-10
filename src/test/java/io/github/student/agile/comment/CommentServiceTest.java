package io.github.student.agile.comment;

import io.github.student.agile.issue.Issue;
import io.github.student.agile.issue.IssueRepository;
import io.github.student.agile.user.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import static io.github.student.agile.builder.CommentBuilder.RANDOM_COMMENT_BODY;
import static io.github.student.agile.builder.CommentBuilder.createCommentMROWithCommentID;
import static io.github.student.agile.builder.CommentBuilder.createDefaultCommentMRO;
import static io.github.student.agile.builder.UserBuilder.CURRENT_USER_UUID;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.builder.UserBuilder.prepareAnotherUserMock;
import static io.github.student.agile.common.exception.ExceptionMessages.COMMENT_DOES_NOT_EXISTS;
import static io.github.student.agile.common.exception.ExceptionMessages.FORBIDDEN_COMMENT_ACCESS;
import static io.github.student.agile.common.exception.ExceptionMessages.ISSUE_DOES_NOT_EXISTS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommentServiceTest {

    private static final int ISSUE_ID = 1;
    private static final int COMMENT_ID = 10;

    @Mock
    private UserService userService;
    @Mock
    private CommentRepository commentRepository;
    @Mock
    private IssueRepository issueRepository;

    private CommentServiceImpl commentService;
    private Issue issue;

    @BeforeEach
    void setUp() {
        commentService = new CommentServiceImpl(userService, new CommentDTOMapper(userService), commentRepository, issueRepository);
        issue = Issue.builder().id(ISSUE_ID).comments(new HashSet<>()).build();
    }

    @Test
    void getAllCommentsForIssueID_happyPathTest() {
        issue.getComments().add(comment(CURRENT_USER_UUID));
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.of(issue));
        when(userService.getUserByUUID(CURRENT_USER_UUID)).thenReturn(createCurrentLoggedInUser());

        List<CommentDTO> comments = commentService.getAllCommentsForIssueID(ISSUE_ID);

        assertEquals(1, comments.size());
        assertEquals(COMMENT_ID, comments.get(0).getCommentID());
        assertEquals(RANDOM_COMMENT_BODY, comments.get(0).getBody());
        assertEquals(createCurrentLoggedInUser(), comments.get(0).getAuthor());
    }

    @Test
    void getAllCommentsForIssueID_throwsIssueDoesNotExistsExceptionTest() {
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.empty());

        Exception exception = assertThrows(RuntimeException.class, () -> commentService.getAllCommentsForIssueID(ISSUE_ID));

        assertEquals(ISSUE_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    void addCommentToIssue_happyPathTest() {
        CommentMRO mro = createDefaultCommentMRO(ISSUE_ID);
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.of(issue));

        CommentDTO created = commentService.addCommentToIssue(mro);

        assertEquals(mro.getBody(), created.getBody());
        assertEquals(createCurrentLoggedInUser(), created.getAuthor());
        assertEquals(1, issue.getComments().size());
        verify(commentRepository).save(issue.getComments().iterator().next());
        verify(issueRepository).save(issue);
    }

    @Test
    void addCommentToIssue_throwsIssueDoesNotExistsExceptionTest() {
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
        when(issueRepository.findById(ISSUE_ID)).thenReturn(Optional.empty());

        Exception exception = assertThrows(RuntimeException.class, () -> commentService.addCommentToIssue(createDefaultCommentMRO(ISSUE_ID)));

        assertEquals(ISSUE_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    void updateComment_happyPathTest() {
        Comment comment = comment(CURRENT_USER_UUID);
        CommentMRO mro = createCommentMROWithCommentID(ISSUE_ID, COMMENT_ID);
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
        when(commentRepository.findById(COMMENT_ID)).thenReturn(Optional.of(comment));

        CommentDTO updated = commentService.updateComment(mro);

        assertEquals(COMMENT_ID, updated.getCommentID());
        assertEquals(mro.getBody(), updated.getBody());
        assertEquals(createCurrentLoggedInUser(), updated.getAuthor());
        verify(commentRepository).save(comment);
    }

    @Test
    void updateComment_throwsCommentDoesNotExistsExceptionTest() {
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
        when(commentRepository.findById(COMMENT_ID)).thenReturn(Optional.empty());

        Exception exception = assertThrows(RuntimeException.class,
                () -> commentService.updateComment(createCommentMROWithCommentID(ISSUE_ID, COMMENT_ID)));

        assertEquals(COMMENT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    void updateComment_throwsForbiddenCommentAccessExceptionTest() {
        Comment comment = comment(CURRENT_USER_UUID);
        when(userService.getCurrentLoggedUser()).thenReturn(prepareAnotherUserMock());
        when(commentRepository.findById(COMMENT_ID)).thenReturn(Optional.of(comment));

        Exception exception = assertThrows(RuntimeException.class,
                () -> commentService.updateComment(createCommentMROWithCommentID(ISSUE_ID, COMMENT_ID)));

        assertEquals(FORBIDDEN_COMMENT_ACCESS, exception.getMessage());
        assertEquals(RANDOM_COMMENT_BODY, comment.getBody());
        verify(commentRepository, never()).save(comment);
    }

    @Test
    void deleteComment_happyPathTest() {
        Comment comment = comment(CURRENT_USER_UUID);
        issue.getComments().add(comment);
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
        when(commentRepository.findById(COMMENT_ID)).thenReturn(Optional.of(comment));
        when(issueRepository.findByCommentsContaining(comment)).thenReturn(issue);

        commentService.deleteComment(COMMENT_ID);

        assertTrue(issue.getComments().isEmpty());
        verify(issueRepository).save(issue);
        verify(commentRepository).deleteById(COMMENT_ID);
    }

    @Test
    void deleteComment_throwsCommentDoesNotExistsExceptionTest() {
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
        when(commentRepository.findById(COMMENT_ID)).thenReturn(Optional.empty());

        Exception exception = assertThrows(RuntimeException.class, () -> commentService.deleteComment(COMMENT_ID));

        assertEquals(COMMENT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    void deleteComment_throwsForbiddenCommentAccessExceptionTest() {
        Comment comment = comment(CURRENT_USER_UUID);
        issue.getComments().add(comment);
        when(userService.getCurrentLoggedUser()).thenReturn(prepareAnotherUserMock());
        when(commentRepository.findById(COMMENT_ID)).thenReturn(Optional.of(comment));

        Exception exception = assertThrows(RuntimeException.class, () -> commentService.deleteComment(COMMENT_ID));

        assertEquals(FORBIDDEN_COMMENT_ACCESS, exception.getMessage());
        assertFalse(issue.getComments().isEmpty());
        verify(commentRepository, never()).deleteById(COMMENT_ID);
    }

    private Comment comment(String createdBy) {
        Comment comment = Comment.builder().id(COMMENT_ID).body(RANDOM_COMMENT_BODY).build();
        comment.setCreatedBy(createdBy);
        return comment;
    }
}
