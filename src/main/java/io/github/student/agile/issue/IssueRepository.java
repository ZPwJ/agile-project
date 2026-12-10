package io.github.student.agile.issue;

import io.github.student.agile.comment.Comment;
import io.github.student.agile.sprint.Sprint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IssueRepository extends JpaRepository<Issue, Integer> {

    List<Issue> findAllBySprint(Sprint sprint);
    List<Issue> findAllByProjectID(Integer projectID);
    List<Issue> findAllByAssigneeID(String assigneeID);
    Issue findByCommentsContaining(Comment comment);
}