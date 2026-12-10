package io.github.student.agile.analytics;

import io.github.student.agile.issue.Estimation;

import java.time.ZonedDateTime;

record IssueSnapshot(Integer issueId, Integer sprintId, Integer statusId, Estimation estimation, ZonedDateTime changedAt) {
}