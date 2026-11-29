package io.github.student.agile.resource.service;

import io.github.student.agile.resource.dto.BurndownDTO;

public interface BurndownService {

    BurndownDTO getBurndown(Integer sprintID);
}
