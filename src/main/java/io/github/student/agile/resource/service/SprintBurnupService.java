package io.github.student.agile.resource.service;

import io.github.student.agile.resource.dto.SprintBurnupDTO;

public interface SprintBurnupService {

    SprintBurnupDTO getSprintBurnup(Integer sprintId);
}