
package io.github.student.agile.resource.dto;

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

    private Integer velocity;
}
