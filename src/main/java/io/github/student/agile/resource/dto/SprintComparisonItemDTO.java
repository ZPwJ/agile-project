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
public class SprintComparisonItemDTO {

    private Integer projectId;
    private Integer sprintId;
    private String sprintName;
    private ZonedDateTime startDate;
    private ZonedDateTime endDate;
    private Boolean active;
    private Boolean isDone;
    private Integer totalIssues;
    private Integer completedIssues;
    private Integer uncompletedIssues;
    private Integer velocity;
    private Integer uncompletedEstimateSum;
    private String estimationUnit;
}