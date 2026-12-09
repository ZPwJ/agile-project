package io.github.student.agile.resource.service;

import io.github.student.agile.exception.definition.NullIdentifierException;
import io.github.student.agile.exception.definition.SprintNotFoundException;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueSnapshot;
import io.github.student.agile.resource.dto.SprintSummaryDTO;
import io.github.student.agile.resource.mapper.SprintSummaryDTOMapper;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.repository.SprintScopeEventRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.SprintScopeEventType.START;

@Service
@Transactional
@RequiredArgsConstructor
public class SprintSummaryServiceImpl implements SprintSummaryService {

    private final SprintRepository sprintRepository;
    private final IssueRepository issueRepository;
    private final SprintFinalSnapshotReader finalSnapshotReader;
    private final SprintScopeEventRepository sprintScopeEventRepository;
    private final SprintSummaryDTOMapper sprintSummaryDTOMapper;

    @Override
    public SprintSummaryDTO getSprintSummary(Integer sprintId) {


        Sprint sprint = sprintRepository.findById(Optional.ofNullable(sprintId).orElseThrow(NullIdentifierException::new))
                .orElseThrow(SprintNotFoundException::new);

        int startEventCount = sprintScopeEventRepository.countBySprintIdAndType(sprint.getId(), START);
        Integer initialIssueCount = startEventCount > 0 ? startEventCount : null;

        if (Boolean.TRUE.equals(sprint.getIsDone())) {
            List<SprintIssueSnapshot> snapshots = finalSnapshotReader.read(sprint);

            int completedIssues = (int) snapshots.stream()
                    .filter(snapshot -> Boolean.TRUE.equals(snapshot.getCompleted()))
                    .count();
            int uncompletedIssues = snapshots.size() - completedIssues;
            int velocity = snapshots.stream()
                    .filter(snapshot -> Boolean.TRUE.equals(snapshot.getCompleted()))
                    .mapToInt(snapshot -> snapshot.getEstimation() == null ? 0 : snapshot.getEstimation())
                    .sum();
            int uncompletedEstimateSum = snapshots.stream()
                    .filter(snapshot -> !Boolean.TRUE.equals(snapshot.getCompleted()))
                    .mapToInt(snapshot -> snapshot.getEstimation() == null ? 0 : snapshot.getEstimation())
                    .sum();

            return sprintSummaryDTOMapper.map(
                    sprint,
                    initialIssueCount,
                    snapshots.size(),
                    completedIssues,
                    uncompletedIssues,
                    velocity,
                    uncompletedEstimateSum
            );
        }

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
                initialIssueCount,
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
