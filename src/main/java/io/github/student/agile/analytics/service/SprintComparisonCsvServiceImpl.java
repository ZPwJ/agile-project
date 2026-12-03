package io.github.student.agile.analytics.service;

import org.springframework.stereotype.Service;

import java.time.LocalDate;

/**
 * Placeholder until #145 is implemented.
 */
@Service
public class SprintComparisonCsvServiceImpl implements SprintComparisonCsvService {

    @Override
    public String export(Integer projectId, LocalDate from, LocalDate to) {
        throw NotImplemented.forIssue("#145");
    }
}
