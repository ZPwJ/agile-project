package io.github.student.agile.core.service;

import io.github.student.agile.core.domain.IssueStatus;

import java.util.List;

public interface IssueStatusService {

    List<IssueStatus> getAllIssueStatuses();
}
