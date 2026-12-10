package io.github.student.agile.commitment;


import java.util.Set;

interface CommitmentRuleService {

    Set<CommitmentRuleDTO> getAllRules(Integer projectID);
    CommitmentRuleDTO defineRule(Integer projectID, String rule);
    CommitmentRuleDTO updateRule(Integer ruleID, String rule);
    void deleteRule(Integer projectID, Integer ruleID);
    void deleteAllRules(Integer projectID);
}
