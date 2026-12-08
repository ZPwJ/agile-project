package io.github.student.agile.core.repository;

import io.github.student.agile.core.domain.CommitmentRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CommitmentRuleRepository extends JpaRepository<CommitmentRule, Integer> {

}
