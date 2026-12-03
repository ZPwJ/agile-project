package io.github.student.agile.analytics.service;

import io.github.student.agile.analytics.dto.SprintComparisonDTO;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

/**
 * Placeholder until #141 and #144 is implemented.
 */
@Service
public class SprintComparisonServiceImpl implements SprintComparisonService {

    @Override
    public SprintComparisonDTO compare(Integer projectId, LocalDate from, LocalDate to) {
        throw NotImplemented.forIssue("#141");
    }
}
