package io.github.student.agile.resource.repository;

import io.github.student.agile.resource.domain.IssueHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IssueHistoryRepository extends JpaRepository<IssueHistory, Integer> {

    List<IssueHistory> findAllBySprintIdOrderByChangedAtAsc(Integer sprintId);

    List<IssueHistory> findAllByIssueIdOrderByChangedAtAsc(Integer issueId);
}