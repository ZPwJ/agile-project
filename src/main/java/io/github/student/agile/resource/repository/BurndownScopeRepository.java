package io.github.student.agile.resource.repository;

import io.github.student.agile.resource.domain.BurndownScope;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface BurndownScopeRepository extends JpaRepository<BurndownScope, Long> {

    List<BurndownScope> findAllBySprintId(Integer sprintId);

    Optional<BurndownScope> findBySprintIdAndIssueId(Integer sprintId, Integer issueId);

    @Query("select count(b) > 0 from BurndownScope b where b.issueId = :issueId and b.sprint.active = true")
    boolean existsInActiveSprint(Integer issueId);
}