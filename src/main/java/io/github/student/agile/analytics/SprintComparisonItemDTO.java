package io.github.student.agile.analytics;

import io.github.student.agile.issue.EstimationUnit;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.ZonedDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
class SprintComparisonItemDTO {
    private Integer sprintId;
    private String sprintName;
    private ZonedDateTime startDate;
    private ZonedDateTime endDate;
    private ZonedDateTime closedAt;
    private Boolean active;
    private Boolean isDone;
    private Integer initialIssueCount;
    private Integer doneCount;
    private Integer notDoneCount;
    private Integer velocity;
    private Integer remainingEstimation;
    private EstimationUnit unit;
    private Double completionRate;
}