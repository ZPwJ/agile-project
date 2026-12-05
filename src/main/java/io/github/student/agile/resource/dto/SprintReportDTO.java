package io.github.student.agile.resource.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.ZonedDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SprintReportDTO {
    private Integer sprintId;
    private String name;
    private Integer projectId;
    private ZonedDateTime startTime;
    private ZonedDateTime endTime;
    private String sprintStatusDesc;
    private int issuesAtStart;
    private int currentIssues;
    private int finishedIssues;
    private int unfinishedIssues;
    private int velocity;
    private int unfinishedEstimation;
}
