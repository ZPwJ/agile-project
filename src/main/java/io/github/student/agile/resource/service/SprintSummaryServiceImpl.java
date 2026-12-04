package io.github.student.agile.resource.service;

import io.github.student.agile.exception.definition.NullIdentifierException;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.SprintSummaryDTO;
import io.github.student.agile.resource.mapper.SprintSummaryDTOMapper;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;

@Service
@Transactional
@RequiredArgsConstructor
public class SprintSummaryServiceImpl implements SprintSummaryService {

    private final SprintRepository sprintRepository;
    private final IssueRepository issueRepository;
    private final SprintSummaryDTOMapper sprintSummaryDTOMapper;

    @Override
    public SprintSummaryDTO getSprintSummary(Integer sprintId) {

        Sprint sprint = sprintRepository.findById(Optional.ofNullable(sprintId).orElseThrow(NullIdentifierException::new))
                .orElseThrow(() -> new IllegalArgumentException(SPRINT_DOES_NOT_EXISTS));

        List<Issue> sprintIssues = issueRepository.findAllBySprint(sprint);

        int completedIssues = (int) sprintIssues.stream()
                .filter(this::isDoneIssue)
                .count();

        int uncompletedIssues = sprintIssues.size() - completedIssues;

        int velocity = sprintIssues.stream()
                .filter(this::isDoneIssue)
                .mapToInt(this::safeEstimation)
                .sum();

        int uncompletedEstimateSum = sprintIssues.stream()
                .filter(issue -> !isDoneIssue(issue))
                .mapToInt(this::safeEstimation)
                .sum();

        return sprintSummaryDTOMapper.map(
                sprint,
                sprintIssues.size(),
                completedIssues,
                uncompletedIssues,
                velocity,
                uncompletedEstimateSum
        );
    }

    private boolean isDoneIssue(Issue issue) {
        return issue.getIssueStatus() != null && DONE.getStatusID().equals(issue.getIssueStatus().getId());
    }

    private int safeEstimation(Issue issue) {
        return issue.getEstimation() == null ? 0 : issue.getEstimation();
    }
}



