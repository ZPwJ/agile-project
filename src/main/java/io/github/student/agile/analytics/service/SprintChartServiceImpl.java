package io.github.student.agile.analytics.service;

import io.github.student.agile.analytics.dto.BurndownDTO;
import io.github.student.agile.analytics.dto.BurnupDTO;
import org.springframework.stereotype.Service;

/**
 * Placeholder until #142 and #143 is implemented.
 */
@Service
public class SprintChartServiceImpl implements SprintChartService {

    @Override
    public BurndownDTO getBurndown(Integer sprintId) {
        throw NotImplemented.forIssue("#142");
    }

    @Override
    public BurnupDTO getBurnup(Integer sprintId) {
        throw NotImplemented.forIssue("#143");
    }
}
