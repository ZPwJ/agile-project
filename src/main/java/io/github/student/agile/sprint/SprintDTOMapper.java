package io.github.student.agile.sprint;

import org.springframework.stereotype.Component;

@Component
class SprintDTOMapper {

    public SprintDTO map(Sprint from) {
        return SprintDTO.builder()
                .id(from.getId())
                .name(from.getName())
                .startTime(from.getStartDate())
                .endTime(from.getEndDate())
                .sprintGoal(from.getSprintGoal())
                .active(from.getActive())
                .projectID(from.getProject().getId())
                .build();
    }
}
