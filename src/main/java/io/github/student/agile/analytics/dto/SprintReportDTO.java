
package io.github.student.agile.analytics.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SprintReportDTO {

    private Integer projectId;
    private Integer sprintId;
    private String sprintName;

    private LocalDate startDate;
    private LocalDate endDate;

    private Integer completedTasks;
    private Integer incompleteTasks;

    @Schema(description = "Velocity sprintu, czyli suma estymacji ukończonych zadań, wyrażona w story points (SP).", example = "21")
    private Integer velocity;
}
