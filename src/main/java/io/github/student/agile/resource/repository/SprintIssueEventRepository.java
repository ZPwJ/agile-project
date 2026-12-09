package io.github.student.agile.resource.repository;

import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.domain.dictionary.SprintIssueEventType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface SprintIssueEventRepository extends JpaRepository<SprintIssueEvent, Integer> {

    Optional<SprintIssueEvent> findFirstBySprintIdAndIssueIdAndTypeInOrderByOccurredAtDescIdDesc(
            Integer sprintId, Integer issueId, Collection<SprintIssueEventType> types);

    List<SprintIssueEvent> findAllBySprintIdOrderByOccurredAtAscIdAsc(Integer sprintId);

    List<SprintIssueEvent> findAllBySprintIdInOrderByOccurredAtAscIdAsc(Collection<Integer> sprintIds);

    long countBySprintIdAndType(Integer sprintId, SprintIssueEventType type);
}
