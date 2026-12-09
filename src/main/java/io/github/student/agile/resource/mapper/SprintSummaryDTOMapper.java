package io.github.student.agile.resource.mapper;

import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.SprintSummaryDTO;
import org.springframework.stereotype.Component;

@Component
public class SprintSummaryDTOMapper {

    public SprintSummaryDTO map(Sprint sprint,
                                Integer initialIssueCount,
                                int totalIssues,
                                int completedIssues,
                                int uncompletedIssues,
                                int velocity,
                                int uncompletedEstimateSum) {
        return SprintSummaryDTO.builder()
                .sprintId(sprint.getId())
                .sprintName(sprint.getName())
                .projectId(sprint.getProject().getId())
                .startDate(sprint.getStartDate())
                .endDate(sprint.getEndDate())
                .initialIssueCount(initialIssueCount)
                .totalIssues(totalIssues)
                .completedIssues(completedIssues)
                .uncompletedIssues(uncompletedIssues)
                .velocity(velocity)
                .uncompletedEstimateSum(uncompletedEstimateSum)
                .estimationUnit("STORY_POINTS")
                .build();
    }
}
