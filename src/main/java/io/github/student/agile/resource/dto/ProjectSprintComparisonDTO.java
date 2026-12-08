package io.github.student.agile.resource.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ProjectSprintComparisonDTO {

    private Integer projectId;
    private String projectName;
    private LocalDate from;
    private LocalDate to;
    private List<SprintComparisonItemDTO> sprints;
}