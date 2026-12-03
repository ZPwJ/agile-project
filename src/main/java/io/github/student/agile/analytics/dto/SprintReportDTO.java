package io.github.student.agile.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SprintReportDTO {

    private Integer sprintId;
    private String sprintName;
    private Integer projectId;
    private SprintState state;
    private Instant startDate;
    private Instant endDate;
    private EstimationUnit unit;
    private boolean historyAvailable;
    private Integer initialIssueCount;
    private Integer completedIssueCount;
    private Integer incompleteIssueCount;
    private Integer velocity;
    private Integer incompletePoints;
}
