package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Comment;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.dto.CommentDTO;
import io.github.student.agile.resource.dto.UserDTO;
import io.github.student.agile.resource.dto.request.CommentMRO;
import io.github.student.agile.resource.mapper.CommentDTOMapper;
import io.github.student.agile.resource.repository.CommentRepository;
import io.github.student.agile.resource.repository.IssueRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.COMMENT_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.FORBIDDEN_COMMENT_ACCESS;

@Service
@RequiredArgsConstructor
public class CommentServiceImpl implements CommentService {

    private final UserService userService;
    private final CommentDTOMapper commentDTOMapper;
    private final CommentRepository commentRepository;
    private final IssueRepository issueRepository;
    private final ProjectAccessService projectAccessService;

    @Override
    public List<CommentDTO> getAllCommentsForIssueID(Integer issueID) {

        Issue issue = projectAccessService.findAccessibleIssue(issueID);

        return issue.getComments()
                .stream()
                .map(commentDTOMapper::mapV2)
                .collect(Collectors.toList());
    }

    @Override
    public CommentDTO addCommentToIssue(CommentMRO comment) {

        UserDTO currentLoggedInUser = userService.getCurrentLoggedUser();
        Issue commentedIssue = projectAccessService.findAccessibleIssue(comment.getIssueID());

        Comment createdComment = Comment.builder()
                .body(comment.getBody())
                .build();
        commentRepository.save(createdComment);

        Set<Comment> issueComments = commentedIssue.getComments();
        issueComments.add(createdComment);
        issueRepository.save(commentedIssue);

        return commentDTOMapper.map(createdComment, currentLoggedInUser);
    }

    @Override
    public CommentDTO updateComment(CommentMRO comment) {

        UserDTO currentLoggedInUser = userService.getCurrentLoggedUser();

        Comment updatedComment = commentRepository.findById(comment.getCommentID())
                .orElseThrow(() -> new RuntimeException(COMMENT_DOES_NOT_EXISTS));
        findAccessibleIssueOf(updatedComment);

        if (updatedComment.getCreatedBy().equals(currentLoggedInUser.getUuid())) {
            updatedComment.setBody(comment.getBody());
            commentRepository.save(updatedComment);
        } else {
            throw new RuntimeException(FORBIDDEN_COMMENT_ACCESS);
        }

        return commentDTOMapper.map(updatedComment, currentLoggedInUser);
    }

    @Override
    public void deleteComment(Integer commentID) {

        UserDTO currentLoggedInUser = userService.getCurrentLoggedUser();

        Comment comment = commentRepository.findById(commentID)
                .orElseThrow(() -> new RuntimeException(COMMENT_DOES_NOT_EXISTS));
        Issue updatedIssue = findAccessibleIssueOf(comment);

        if (comment.getCreatedBy().equals(currentLoggedInUser.getUuid())) {

            Set<Comment> issueComments = updatedIssue.getComments();
            issueComments.remove(comment);
            issueRepository.save(updatedIssue);

            commentRepository.deleteById(commentID);
        } else {
            throw new RuntimeException(FORBIDDEN_COMMENT_ACCESS);
        }
    }

    private Issue findAccessibleIssueOf(Comment comment) {
        return projectAccessService.findAccessibleIssue(issueRepository.findByCommentsContaining(comment).getId());
    }
}
