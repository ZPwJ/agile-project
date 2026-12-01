package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueHistory;

import java.util.List;

public interface IssueHistoryService {

    IssueHistory recordSnapshot(Issue issue);

    IssueHistory recordExplicitSnapshot(Integer issueId, Integer sprintId, Integer statusId, Integer estimation);

    List<IssueHistory> getSprintHistory(Integer sprintId);
}