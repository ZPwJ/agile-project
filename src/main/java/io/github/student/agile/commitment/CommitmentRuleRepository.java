package io.github.student.agile.commitment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
interface CommitmentRuleRepository extends JpaRepository<CommitmentRule, Integer> {

}
