package io.github.student.agile.service;

import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.SprintMetrics;
import io.github.student.agile.resource.service.SprintMetricsServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntity;
import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithStatusAndEstimation;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusEnum.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusEnum.IN_PROGRESS;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusEnum.TO_DO;
import static org.junit.jupiter.api.Assertions.assertEquals;

class SprintMetricsServiceTest {

    private final SprintMetricsServiceImpl sprintMetricsService = new SprintMetricsServiceImpl();

    @Test
    @DisplayName("given no issues, when calculating sprint metrics, then all metrics are zero")
    void shouldReturnZeroMetricsWhenThereAreNoIssues() {
        List<Issue> issues = List.of();

        SprintMetrics metrics = sprintMetricsService.calculate(issues);

        assertEquals(new SprintMetrics(0, 0, 0, 0), metrics);
    }

    @Test
    @DisplayName("given done and unfinished issues, when calculating sprint metrics, then velocity sums only done story points")
    void shouldSumOnlyDoneStoryPointsInVelocityWhenThereAreUnfinishedIssues() {
        List<Issue> issues = List.of(
                createIssueEntityWithStatusAndEstimation(DONE, 3),
                createIssueEntityWithStatusAndEstimation(DONE, 5),
                createIssueEntityWithStatusAndEstimation(IN_PROGRESS, 8),
                createIssueEntityWithStatusAndEstimation(TO_DO, 2));

        SprintMetrics metrics = sprintMetricsService.calculate(issues);

        assertEquals(new SprintMetrics(2, 2, 18, 8), metrics);
    }

    @Test
    @DisplayName("given issues without estimation, when calculating sprint metrics, then those issues count as zero story points")
    void shouldCountZeroStoryPointsWhenIssuesHaveNoEstimation() {
        List<Issue> issues = List.of(
                createIssueEntityWithStatusAndEstimation(DONE, null),
                createIssueEntityWithStatusAndEstimation(DONE, 5),
                createIssueEntityWithStatusAndEstimation(TO_DO, null));

        SprintMetrics metrics = sprintMetricsService.calculate(issues);

        assertEquals(new SprintMetrics(2, 1, 5, 5), metrics);
    }

    @Test
    @DisplayName("given issue without status, when calculating sprint metrics, then the issue counts as uncompleted")
    void shouldCountIssueAsUncompletedWhenIssueHasNoStatus() {
        List<Issue> issues = List.of(createIssueEntity());

        SprintMetrics metrics = sprintMetricsService.calculate(issues);

        assertEquals(new SprintMetrics(0, 1, 13, 0), metrics);
    }
}
