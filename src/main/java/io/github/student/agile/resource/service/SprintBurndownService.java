package io.github.student.agile.resource.service;

import io.github.student.agile.resource.dto.SprintBurndownDTO;

public interface SprintBurndownService {

    SprintBurndownDTO getSprintBurndown(Integer sprintId);
}
