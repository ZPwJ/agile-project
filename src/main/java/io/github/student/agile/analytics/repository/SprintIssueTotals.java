package io.github.student.agile.analytics.repository;

public interface SprintIssueTotals {

    Integer getSprintId();

    Long getIssueCount();

    Long getCompletedCount();

    Long getTotalPoints();

    Long getCompletedPoints();
}
