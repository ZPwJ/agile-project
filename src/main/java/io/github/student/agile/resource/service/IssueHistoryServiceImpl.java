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
        Integer sprintId = isNull(issue.getSprint()) ? null : issue.getSprint().getId();
        Integer statusId = isNull(issue.getIssueStatus()) ? null : issue.getIssueStatus().getId();
        return recordExplicitSnapshot(issue.getId(), sprintId, statusId, issue.getEstimation());
    }

    @Override
    public IssueHistory recordExplicitSnapshot(Integer issueId, Integer sprintId, Integer statusId, Integer estimation) {
        IssueHistory history = IssueHistory.builder()
                .issueId(issueId)
                .sprintId(sprintId)
                .statusId(statusId)
                .estimation(estimation)
                .changedAt(ZonedDateTime.now())
                .build();
        return issueHistoryRepository.save(history);
    }

    @Override
    public List<IssueHistory> getSprintHistory(Integer sprintId) {
        return issueHistoryRepository.findAllBySprintIdOrderByChangedAtAsc(sprintId);
    }
}