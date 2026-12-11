package io.github.student.agile.analytics.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.ZonedDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SingleSprintReportDTO {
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
    @Schema(description = "Suma estymacji ukończonych zadań, wyrażona w story points (SP).", example = "21")
    private int velocity;

    @Schema(description = "Suma estymacji nieukończonych zadań, wyrażona w story points (SP).", example = "8")
    private int unfinishedEstimation;
}
