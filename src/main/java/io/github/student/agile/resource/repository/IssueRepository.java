package io.github.student.agile.resource.repository;

import io.github.student.agile.resource.analytics.SprintIssueState;
import io.github.student.agile.resource.analytics.SprintIssueStateRow;
import io.github.student.agile.resource.domain.Comment;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Sprint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface IssueRepository extends JpaRepository<Issue, Integer> {

    List<Issue> findAllBySprint(Sprint sprint);
    List<Issue> findAllByAssigneeID(String assigneeID);
    Issue findByCommentsContaining(Comment comment);

    /**
     * Status and estimation of the issues currently assigned to a sprint, in a single query.
     * A projection is used instead of {@code Issue} entities, because loading entities would also load
     * their eager {@code comments} with a separate query per issue. An issue without a status is included
     * with {@code statusId = null}.
     */
    @Query("select new io.github.student.agile.resource.analytics.SprintIssueState(s.id, i.estimation) "
            + "from Issue i left join i.issueStatus s where i.sprint.id = :sprintId")
    List<SprintIssueState> findStatesBySprintId(@Param("sprintId") Integer sprintId);

    /**
     * Status and estimation of the issues currently assigned to any of the given sprints, with the sprint id,
     * in a single query (e.g. for the project sprint comparison). Like {@link #findStatesBySprintId},
     * it uses a projection instead of {@code Issue} entities and keeps issues without a status.
     */
    @Query("select new io.github.student.agile.resource.analytics.SprintIssueStateRow(i.sprint.id, s.id, i.estimation) "
            + "from Issue i left join i.issueStatus s where i.sprint.id in :sprintIds")
    List<SprintIssueStateRow> findStatesBySprintIdIn(@Param("sprintIds") Collection<Integer> sprintIds);
}
