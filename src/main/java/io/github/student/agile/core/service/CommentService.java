package io.github.student.agile.core.service;

import io.github.student.agile.core.dto.CommentDTO;
import io.github.student.agile.core.dto.request.CommentMRO;

import java.util.List;

public interface CommentService {

    List<CommentDTO> getAllCommentsForIssueID(Integer issueID);
    CommentDTO addCommentToIssue(CommentMRO comment);
    CommentDTO updateComment(CommentMRO comment);
    void deleteComment(Integer commentID);
}
