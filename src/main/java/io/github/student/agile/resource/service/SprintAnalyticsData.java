package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintScopeEvent;
import io.github.student.agile.resource.domain.dictionary.SprintScopeEventType;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public record SprintAnalyticsData(
        Sprint sprint,
        List<SprintIssueData> issues,
        List<SprintScopeEvent> scopeEvents
) {

    public boolean hasCompleteScopeHistory() {

        if (scopeEvents.isEmpty()) {
            return false;
        }

        Set<Integer> scope = new HashSet<>();
        for (SprintScopeEvent event : scopeEvents) {
            if (event.getType() != SprintScopeEventType.REMOVED) {
                scope.add(event.getIssueId());
            } else if (!scope.remove(event.getIssueId())) {
                return false;
            }
        }

        Set<Integer> sprintIssueIds = issues.stream()
                .map(SprintIssueData::issueId)
                .collect(Collectors.toSet());
        return scope.equals(sprintIssueIds);
    }
}
