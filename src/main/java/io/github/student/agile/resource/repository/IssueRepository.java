package io.github.student.agile.resource.repository;

import io.github.student.agile.resource.domain.Comment;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Sprint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IssueRepository extends JpaRepository<Issue, Integer> {

    @Query("select coalesce(i.projectID, s.project.id) from Issue i left join i.sprint s where i.id = :id")
    Optional<Integer> findProjectIdById(Integer id);

    List<Issue> findAllBySprint(Sprint sprint);
    List<Issue> findAllByAssigneeID(String assigneeID);
    Issue findByCommentsContaining(Comment comment);

    Integer countIssuesBySprint_Id(Integer sprintId);

    @Query("""
        SELECT COUNT(i)
        FROM Issue i
        JOIN i.issueStatus s
        WHERE i.sprint.id = :sprintId
        AND s.statusName = 'DONE'
    """)
    Integer countIssuesDoneBySprint_Id(Integer sprintId);

    @Query("""
        SELECT COALESCE( SUM(i.estimation), 0 )
        FROM Issue i
        JOIN i.issueStatus s
        WHERE i.sprint.id = :sprintId
        AND s.statusName = 'DONE'
    """)
    Integer sumVelocityIssuesDoneBySprint_Id(Integer sprintId);


    @Query("""
        SELECT COALESCE( SUM(i.estimation), 0 )
        FROM Issue i
        LEFT JOIN i.issueStatus s
        WHERE i.sprint.id = :sprintId
        AND (s.statusName IS NULL OR s.statusName != 'DONE')
    """)
    Integer sumVelocityIssuesNotDoneBySprint_Id(Integer sprintId);

}
