package io.github.student.agile.commitment;

import org.springframework.stereotype.Component;

@Component
class CommitmentRuleDTOMapper {

    public CommitmentRuleDTO map(CommitmentRule from) {
        CommitmentRuleDTO rule = new CommitmentRuleDTO();
        rule.setRuleID(from.getId());
        rule.setRuleName(from.getRule());
        return rule;
    }
}
