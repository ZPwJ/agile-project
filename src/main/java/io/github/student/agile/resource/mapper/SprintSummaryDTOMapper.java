package io.github.student.agile.resource.mapper;

import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintMetrics;
import io.github.student.agile.resource.dto.SprintSummaryDTO;
import org.springframework.stereotype.Component;

@Component
public class SprintSummaryDTOMapper {

    public SprintSummaryDTO map(Sprint sprint, SprintMetrics metrics) {
        return new SprintSummaryDTO(
                sprint.getId(),
                sprint.getName(),
                sprint.getStartDate(),
                sprint.getStartedAt(),
                sprint.getEndedAt(),
                metrics.completedIssues(),
                metrics.uncompletedIssues(),
                metrics.velocity());
    }
}
