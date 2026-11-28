package io.github.student.agile.resource.service;

import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Set;

@Service
public class SprintMetricsServiceImpl implements SprintMetricsService {

    @Override
    public SprintMetrics calculate(boolean reportingScopeReliable, Integer initialIssueCount,
                                   Map<Integer, Integer> estimationsInScope, Set<Integer> completedIssueIDs) {
        if (!reportingScopeReliable) {
            return new SprintMetrics(initialIssueCount, null, null, null, null);
        }

        int completedIssueCount = 0;
        long velocity = 0;
        long uncompletedPoints = 0;
        for (Map.Entry<Integer, Integer> issue : estimationsInScope.entrySet()) {
            Integer estimation = issue.getValue();
            long points = estimation == null ? 0 : Math.max(0, estimation);
            if (completedIssueIDs.contains(issue.getKey())) {
                completedIssueCount++;
                velocity += points;
            } else {
                uncompletedPoints += points;
            }
        }

        int uncompletedIssueCount = estimationsInScope.size() - completedIssueCount;
        return new SprintMetrics(initialIssueCount, completedIssueCount, uncompletedIssueCount,
                velocity, uncompletedPoints);
    }
}
