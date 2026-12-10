package io.github.student.agile.comment;


import java.util.List;

public interface CommentService {

    List<CommentDTO> getAllCommentsForIssueID(Integer issueID);
    CommentDTO addCommentToIssue(CommentMRO comment);
    CommentDTO updateComment(CommentMRO comment);
    void deleteComment(Integer commentID);
}
