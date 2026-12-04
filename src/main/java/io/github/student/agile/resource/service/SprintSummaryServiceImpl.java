package io.github.student.agile.resource.service;

import io.github.student.agile.exception.definition.NullIdentifierException;
import io.github.student.agile.exception.definition.SprintNotFoundException;
import io.github.student.agile.exception.definition.SprintSnapshotNotFoundException;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueSnapshot;
import io.github.student.agile.resource.dto.SprintSummaryDTO;
import io.github.student.agile.resource.mapper.SprintSummaryDTOMapper;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.SprintIssueSnapshotRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;

@Service
@Transactional
@RequiredArgsConstructor
public class SprintSummaryServiceImpl implements SprintSummaryService {

    private final SprintRepository sprintRepository;
    private final IssueRepository issueRepository;
    private final SprintIssueSnapshotRepository sprintIssueSnapshotRepository;
    private final SprintSummaryDTOMapper sprintSummaryDTOMapper;

    @Override
    public SprintSummaryDTO getSprintSummary(Integer sprintId) {


        Sprint sprint = sprintRepository.findById(Optional.ofNullable(sprintId).orElseThrow(NullIdentifierException::new))
                .orElseThrow(SprintNotFoundException::new);

        List<Issue> sprintIssues;
        List<SprintIssueSnapshot> snapshots;

        if (Boolean.TRUE.equals(sprint.getIsDone())) {
            snapshots = sprintIssueSnapshotRepository.findAllBySprintIdOrderByIssueIdAsc(sprint.getId());
            if (snapshots.isEmpty()) {
                throw new SprintSnapshotNotFoundException();
            }
            sprintIssues = List.of();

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
                    snapshots.size(),
                    completedIssues,
                    uncompletedIssues,
                    velocity,
                    uncompletedEstimateSum
            );
        }

        sprintIssues = issueRepository.findAllBySprint(sprint);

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
