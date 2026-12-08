package io.github.student.agile.resource.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SprintComparisonDTO {
    private Integer projectId;
    private String projectName;
    private LocalDate from;
    private LocalDate to;
    private Integer sprintCount;
    private Integer totalVelocity;
    private Double averageVelocity;
    private List<SprintComparisonItemDTO> sprints;
}