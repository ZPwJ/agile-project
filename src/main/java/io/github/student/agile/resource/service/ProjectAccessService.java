package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;

public interface ProjectAccessService {

    Project findAccessibleProject(Integer projectID);
    Sprint findAccessibleSprint(Integer sprintID);
}
