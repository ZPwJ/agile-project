package io.github.student.agile.resource.service;

import io.github.student.agile.resource.dto.BurnupDTO;

public interface BurnupService {

    BurnupDTO getBurnup(Integer sprintID);
}
