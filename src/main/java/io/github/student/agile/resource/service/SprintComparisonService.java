package io.github.student.agile.resource.service;

import io.github.student.agile.resource.dto.SprintComparisonDTO;
import io.github.student.agile.resource.dto.SprintFilter;

public interface SprintComparisonService {

    SprintComparisonDTO compare(Integer projectID, SprintFilter filter);
}
