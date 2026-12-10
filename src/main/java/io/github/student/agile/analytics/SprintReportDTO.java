package io.github.student.agile.analytics;

import io.github.student.agile.issue.EstimationUnit;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.ZonedDateTime;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
class SprintReportDTO {
    private Integer id;
    private String name;
    private Integer projectId;
    private ZonedDateTime startDate;
    private ZonedDateTime endDate;
    private int initialIssueCount;
    private int doneCount;
    private int notDoneCount;
    private int velocity;
    private int remainingEstimation;
    private EstimationUnit unit;
}