package io.github.student.agile.resource.mapper;

import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintMetrics;
import io.github.student.agile.resource.dto.SprintReportDTO;
import org.springframework.stereotype.Component;

@Component
public class SprintReportDTOMapper {

    public SprintReportDTO map(Sprint sprint, SprintMetrics metrics) {
        return new SprintReportDTO(
                sprint.getId(),
                sprint.getName(),
                metrics.completedIssues(),
                metrics.uncompletedIssues(),
                metrics.totalStoryPoints(),
                metrics.velocity());
    }
}
