package io.github.student.agile.core.repository;

import io.github.student.agile.core.domain.IssuePriority;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface IssuePriorityRepository extends JpaRepository<IssuePriority, Integer> {
}
