package io.github.student.agile.resource.service;

import io.github.student.agile.exception.definition.NullIdentifierException;
import io.github.student.agile.exception.definition.SprintNotFoundException;
import io.github.student.agile.exception.definition.SprintSnapshotNotFoundException;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueSnapshot;
import io.github.student.agile.resource.domain.SprintScopeEvent;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.SprintIssueSnapshotRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.repository.SprintScopeEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;

@Component
@RequiredArgsConstructor
public class SprintAnalyticsDataProvider {

    private final SprintRepository sprintRepository;
    private final IssueRepository issueRepository;
    private final SprintIssueSnapshotRepository sprintIssueSnapshotRepository;
    private final SprintScopeEventRepository sprintScopeEventRepository;

    public SprintAnalyticsData getSprintAnalyticsData(Integer sprintId) {

        Sprint sprint = sprintRepository.findById(Optional.ofNullable(sprintId).orElseThrow(NullIdentifierException::new))
                .orElseThrow(SprintNotFoundException::new);

        List<SprintIssueData> issues = Boolean.TRUE.equals(sprint.getIsDone())
                ? getFinishedSprintIssues(sprint)
                : getCurrentSprintIssues(sprint);

        List<SprintScopeEvent> scopeEvents = sprintScopeEventRepository
                .findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId());

        return new SprintAnalyticsData(sprint, issues, scopeEvents);
    }

    private List<SprintIssueData> getFinishedSprintIssues(Sprint sprint) {

        List<SprintIssueSnapshot> snapshots = sprintIssueSnapshotRepository.findAllBySprintIdOrderByIssueIdAsc(sprint.getId());
        if (snapshots.isEmpty()) {
            throw new SprintSnapshotNotFoundException();
        }

        return snapshots.stream()
                .map(snapshot -> new SprintIssueData(
                        snapshot.getIssueId(),
                        safeEstimation(snapshot.getEstimation()),
                        Boolean.TRUE.equals(snapshot.getCompleted()),
                        snapshot.getCompletedAt()))
                .toList();
    }

    private List<SprintIssueData> getCurrentSprintIssues(Sprint sprint) {

        return issueRepository.findAllBySprint(sprint).stream()
                .map(issue -> new SprintIssueData(
                        issue.getId(),
                        safeEstimation(issue.getEstimation()),
                        isDoneIssue(issue),
                        issue.getCompletedAt()))
                .toList();
    }

    private boolean isDoneIssue(Issue issue) {
        return issue.getIssueStatus() != null && DONE.getStatusID().equals(issue.getIssueStatus().getId());
    }

    private int safeEstimation(Integer estimation) {
        return estimation == null ? 0 : estimation;
    }
}
