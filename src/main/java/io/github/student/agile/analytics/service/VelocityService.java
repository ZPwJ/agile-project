package io.github.student.agile.analytics.service;

import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;

@Service
@RequiredArgsConstructor
public class VelocityService {

    private final SprintRepository sprintRepository;
    private final IssueRepository issueRepository;

    @Transactional(readOnly = true)
    public int calculateVelocity(Integer sprintId) {
        Sprint sprint = sprintRepository.findById(sprintId)
                .orElseThrow(() -> new RuntimeException(SPRINT_DOES_NOT_EXISTS));

        return issueRepository.findAllBySprint(sprint)
                .stream()
                .filter(issue -> issue.getIssueStatus() != null)
                .filter(issue -> DONE.getStatusID().equals(issue.getIssueStatus().getId()))
                .map(Issue::getEstimation)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .sum();
    }
}
