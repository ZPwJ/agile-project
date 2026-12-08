package io.github.student.agile.resource.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.ZonedDateTime;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SprintBurndownDTO {

    private Integer sprintId;
    private String sprintName;
    private Integer projectId;
    private ZonedDateTime startDate;
    private ZonedDateTime endDate;
    private String estimationUnit;
    private Boolean historyComplete;
    private List<BurndownPointDTO> points;
}
