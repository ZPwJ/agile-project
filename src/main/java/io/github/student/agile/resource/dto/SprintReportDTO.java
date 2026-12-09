

package io.github.student.agile.resource.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.ZonedDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SprintReportDTO {

    private Integer projectId;
    private Integer sprintId;

    private String sprintName;
    private String name;
    private String sprintStatusDesc;

    private LocalDate startDate;
    private LocalDate endDate;
    private ZonedDateTime startTime;
    private ZonedDateTime endTime;

    private Integer completedTasks;
    private Integer incompleteTasks;

    private Integer issuesAtStart;
    private Integer currentIssues;
    private Integer finishedIssues;
    private Integer unfinishedIssues;
    private Integer unfinishedEstimation;

    private Integer velocity;

}
