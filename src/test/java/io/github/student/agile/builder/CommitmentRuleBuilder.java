package io.github.student.agile.builder;

import io.github.student.agile.resource.domain.CommitmentRule;

public class CommitmentRuleBuilder {

    public static final String RULE_NAME = "Code reviewed by at least one team member";
    public static final String ANOTHER_RULE_NAME = "Unit tests written and passing";
    public static final String UPDATED_RULE_NAME = "Code reviewed by at least two team members";

    public static CommitmentRule createRuleEntity(String rule) {
        CommitmentRule commitmentRule = new CommitmentRule();
        commitmentRule.setRule(rule);
        return commitmentRule;
    }
}
