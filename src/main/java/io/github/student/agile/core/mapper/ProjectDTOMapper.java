package io.github.student.agile.core.mapper;

import io.github.student.agile.core.domain.Project;
import io.github.student.agile.core.dto.ProjectDTO;
import org.springframework.stereotype.Component;

@Component
public class ProjectDTOMapper {

    public ProjectDTO map(Project from) {
        return ProjectDTO.builder()
                .projectID(from.getId())
                .name(from.getName())
                .description(from.getDescription())
                .projectGoal(from.getProjectGoal())
                .build();
    }
}
