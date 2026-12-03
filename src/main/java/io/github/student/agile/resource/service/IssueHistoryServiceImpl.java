package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueHistory;
import io.github.student.agile.resource.repository.IssueHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.ZonedDateTime;
import java.util.List;

import static java.util.Objects.isNull;

@Service
@RequiredArgsConstructor
public class IssueHistoryServiceImpl implements IssueHistoryService {

    private final IssueHistoryRepository issueHistoryRepository;

    @Override
    public IssueHistory recordSnapshot(Issue issue) {
        return recordSnapshot(issue, MonotonicClock.now());
    }

    @Override
    public IssueHistory recordSnapshot(Issue issue, ZonedDateTime changedAt) {
        Integer sprintId = isNull(issue.getSprint()) ? null : issue.getSprint().getId();
        Integer statusId = isNull(issue.getIssueStatus()) ? null : issue.getIssueStatus().getId();
        return save(issue.getId(), sprintId, statusId, issue.getEstimation(), changedAt);
    }

    @Override
    public IssueHistory recordExplicitSnapshot(Integer issueId, Integer sprintId, Integer statusId, Integer estimation) {
        return save(issueId, sprintId, statusId, estimation, MonotonicClock.now());
    }

    private IssueHistory save(Integer issueId, Integer sprintId, Integer statusId, Integer estimation, ZonedDateTime changedAt) {
        IssueHistory history = IssueHistory.builder()
                .issueId(issueId)
                .sprintId(sprintId)
                .statusId(statusId)
                .estimation(estimation)
                .changedAt(changedAt)
                .build();
        return issueHistoryRepository.save(history);
    }

    @Override
    public List<IssueHistory> getSprintHistory(Integer sprintId) {
        return issueHistoryRepository.findAllBySprintIdOrderByChangedAtAsc(sprintId);
    }
}