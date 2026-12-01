package io.github.student.agile.resource.service;

import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueHistory;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.SprintReportDTO;
import io.github.student.agile.resource.repository.IssueHistoryRepository;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;

@Service
@RequiredArgsConstructor
public class SprintAnalyticsServiceImpl implements SprintAnalyticsService {
    private final SprintRepository sprintRepository;
    private final IssueRepository issueRepository;
    private final IssueHistoryRepository issueHistoryRepository;

    @Override
    public SprintReportDTO getSprintReport(Integer sprintId) {
        Sprint sprint = sprintRepository.findById(sprintId).orElseThrow(() -> new ResourceNotFoundException(SPRINT_DOES_NOT_EXISTS));

        List<Issue> current = issueRepository.findAllBySprint(sprint);
        Set<Integer> scopeIds = issueHistoryRepository.findAllForIssuesEverInSprint(sprintId).stream()
                .map(IssueHistory::getIssueId)
                .collect(Collectors.toCollection(HashSet::new));
        current.forEach(issue -> scopeIds.add(issue.getId()));

        List<Issue> scope = issueRepository.findAllById(scopeIds);
        Set<Integer> doneIds = current.stream().filter(this::isDone).map(Issue::getId).collect(Collectors.toSet());
        List<Issue> done = scope.stream().filter(issue -> doneIds.contains(issue.getId())).toList();
        List<Issue> notDone = scope.stream().filter(issue -> !doneIds.contains(issue.getId())).toList();

        return SprintReportDTO.builder()
                .id(sprint.getId())
                .name(sprint.getName())
                .projectId(sprint.getProject().getId())
                .startDate(sprint.getStartDate())
                .endDate(sprint.getEndDate())
                .initialIssueCount(scope.size())
                .doneCount(done.size())
                .notDoneCount(notDone.size())
                .velocity(sumEstimation(done))
                .remainingEstimation(sumEstimation(notDone))
                .build();
    }

    @Override
    public boolean isDone(Issue issue) {
        return issue.getIssueStatus() != null
                && DONE.getStatusID().equals(issue.getIssueStatus().getId());
    }

    private int sumEstimation(List<Issue> issues) {
        return issues.stream()
                .map(Issue::getEstimation)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .sum();
    }
}
