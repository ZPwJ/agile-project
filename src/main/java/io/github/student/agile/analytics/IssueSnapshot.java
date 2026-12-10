package io.github.student.agile.analytics;

import java.time.ZonedDateTime;

record IssueSnapshot(Integer issueId, Integer sprintId, Integer statusId, Integer estimation, ZonedDateTime changedAt) {
}