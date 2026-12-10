package io.github.student.agile.dictionary;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface IssuePriorityRepository extends JpaRepository<IssuePriority, Integer> {
}
