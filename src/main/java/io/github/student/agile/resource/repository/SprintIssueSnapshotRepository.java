package io.github.student.agile.resource.repository;

import io.github.student.agile.resource.domain.SprintIssueSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface SprintIssueSnapshotRepository extends JpaRepository<SprintIssueSnapshot, Long> {

    List<SprintIssueSnapshot> findAllBySprintIdOrderByIssueIdAsc(Integer sprintId);
    List<SprintIssueSnapshot> findAllBySprintIdIn(Collection<Integer> sprintIds);
}

