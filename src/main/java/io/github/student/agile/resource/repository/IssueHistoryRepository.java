package io.github.student.agile.resource.repository;

import io.github.student.agile.resource.domain.IssueHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IssueHistoryRepository extends JpaRepository<IssueHistory, Integer> {

    List<IssueHistory> findAllBySprintIdOrderByChangedAtAsc(Integer sprintId);

    List<IssueHistory> findAllByIssueIdOrderByChangedAtAsc(Integer issueId);

    @Query("select h from IssueHistory h where h.issueId in " +
            "(select h2.issueId from IssueHistory h2 where h2.sprintId = :sprintId) " +
            "order by h.changedAt asc, h.id asc")
    List<IssueHistory> findAllForIssuesEverInSprint(@Param("sprintId") Integer sprintId);
}