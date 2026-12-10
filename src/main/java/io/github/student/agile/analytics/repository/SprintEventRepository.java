package io.github.student.agile.analytics.repository;

import io.github.student.agile.analytics.domain.SprintEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface SprintEventRepository extends JpaRepository<SprintEvent, Integer> {

    List<SprintEvent> findAllBySprintIdOrderByOccurredAtAscIdAsc(Integer sprintId);

    List<SprintEvent> findAllBySprintIdInOrderByOccurredAtAscIdAsc(Collection<Integer> sprintIds);
}