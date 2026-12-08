package io.github.student.agile.resource.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SprintBurnupDTO {

    private Integer sprintId;
    private String unit;
    private Boolean scopeHistoryAvailable;
    private List<BurnupPointDTO> points;
}