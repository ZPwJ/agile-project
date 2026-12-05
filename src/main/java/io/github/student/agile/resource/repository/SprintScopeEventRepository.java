package io.github.student.agile.resource.repository;

import io.github.student.agile.resource.domain.SprintScopeEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SprintScopeEventRepository extends JpaRepository<SprintScopeEvent, Long> {

    List<SprintScopeEvent> findAllBySprintIdOrderByOccurredAtAscIdAsc(Integer sprintId);
}
