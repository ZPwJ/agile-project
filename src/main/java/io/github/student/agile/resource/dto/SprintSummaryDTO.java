package io.github.student.agile.resource.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.ZonedDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SprintSummaryDTO {

    private Integer sprintId;
    private String sprintName;
    private Integer projectId;
    private ZonedDateTime startDate;
    private ZonedDateTime endDate;
    private Integer initialIssueCount;
    private Integer totalIssues;
    private Integer completedIssues;
    private Integer uncompletedIssues;
    private Integer velocity;
    private Integer uncompletedEstimateSum;
    private String estimationUnit;
}
