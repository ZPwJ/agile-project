package io.github.student.agile.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SprintComparisonDTO {

    private Integer projectId;
    private EstimationUnit unit;
    private LocalDate from;
    private LocalDate to;
    @Builder.Default
    private List<SprintComparisonItemDTO> sprints = new ArrayList<>();
}
