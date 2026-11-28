package io.github.student.agile.resource.repository;

import io.github.student.agile.resource.domain.Comment;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Sprint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IssueRepository extends JpaRepository<Issue, Integer> {

    List<Issue> findAllBySprint(Sprint sprint);
    List<Issue> findAllByAssigneeID(String assigneeID);
    Issue findByCommentsContaining(Comment comment);

    // reads only the identifier, so that the sprint can be locked before the issue is loaded
    @Query("select i.sprint.id from Issue i where i.id = :issueID")
    Optional<Integer> findSprintIDByIssueID(@Param("issueID") Integer issueID);
}
