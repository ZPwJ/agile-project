package io.github.student.agile.builder;

import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.domain.dictionary.SprintIssueEventType;

import java.time.ZonedDateTime;

public class SprintIssueEventBuilder {

    public static final Integer EVENT_SPRINT_ID = 1;
    public static final Integer EVENT_ESTIMATION = 8;
    public static final ZonedDateTime EVENT_OCCURRED_AT = ZonedDateTime.parse("2026-01-02T12:00:00Z");

    public static SprintIssueEvent createSprintIssueEvent(Integer sprintId, Integer issueId, SprintIssueEventType type) {
        return createSprintIssueEvent(sprintId, issueId, type, EVENT_ESTIMATION);
    }

    public static SprintIssueEvent createSprintIssueEvent(Integer sprintId, Integer issueId, SprintIssueEventType type,
                                                          Integer estimation) {
        return createSprintIssueEvent(sprintId, issueId, type, estimation, EVENT_OCCURRED_AT);
    }

    public static SprintIssueEvent createSprintIssueEventAt(Integer sprintId, Integer issueId, SprintIssueEventType type,
                                                            ZonedDateTime occurredAt) {
        return createSprintIssueEvent(sprintId, issueId, type, EVENT_ESTIMATION, occurredAt);
    }

    public static SprintIssueEvent createSprintIssueEvent(Integer issueId, SprintIssueEventType type,
                                                          Integer estimation, ZonedDateTime occurredAt) {
        return createSprintIssueEvent(EVENT_SPRINT_ID, issueId, type, estimation, occurredAt);
    }

    public static SprintIssueEvent createSprintIssueEvent(Integer sprintId, Integer issueId, SprintIssueEventType type,
                                                          Integer estimation, ZonedDateTime occurredAt) {
        return SprintIssueEvent.builder()
                .sprintId(sprintId)
                .issueId(issueId)
                .type(type)
                .estimation(estimation)
                .occurredAt(occurredAt)
                .build();
    }
}
