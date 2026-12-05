package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintScopeEvent;

import java.util.List;

public record SprintAnalyticsData(
        Sprint sprint,
        List<SprintIssueData> issues,
        List<SprintScopeEvent> scopeEvents
) {
}
