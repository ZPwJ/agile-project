package io.github.student.agile.resource.repository;

import io.github.student.agile.resource.domain.IssueHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;

@Repository
public interface IssueHistoryRepository extends JpaRepository<IssueHistory, Integer> {

    List<IssueHistory> findAllBySprintIdOrderByChangedAtAsc(Integer sprintId);

    List<IssueHistory> findAllByIssueIdOrderByChangedAtAsc(Integer issueId);

    @Query("select distinct h.issueId from IssueHistory h where h.sprintId = :sprintId")
    Set<Integer> findIssueIdsEverInSprint(@Param("sprintId") Integer sprintId);
}