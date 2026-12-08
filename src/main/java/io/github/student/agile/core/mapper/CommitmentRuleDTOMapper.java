package io.github.student.agile.core.mapper;

import io.github.student.agile.core.domain.CommitmentRule;
import io.github.student.agile.core.dto.CommitmentRuleDTO;
import org.springframework.stereotype.Component;

@Component
public class CommitmentRuleDTOMapper {

    public CommitmentRuleDTO map(CommitmentRule from) {
        CommitmentRuleDTO rule = new CommitmentRuleDTO();
        rule.setRuleID(from.getId());
        rule.setRuleName(from.getRule());
        return rule;
    }
}
