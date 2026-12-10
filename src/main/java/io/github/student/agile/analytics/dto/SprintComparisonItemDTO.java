package io.github.student.agile.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class SprintComparisonItemDTO {

    private Integer sprintId;
    private String sprintName;
    private SprintState state;
    private Instant startDate;
    private Instant endDate;
    private boolean historyAvailable;
    private Integer completedIssueCount;
    private Integer incompleteIssueCount;
    private Integer velocity;
}
