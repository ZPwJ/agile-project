package io.github.student.agile.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class BurndownDTO {

    private Integer sprintId;
    private EstimationUnit unit;
    private boolean historyAvailable;
    @Builder.Default
    private List<BurndownPointDTO> points = new ArrayList<>();
}
