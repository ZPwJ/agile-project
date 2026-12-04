package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintBacklogHistory;

import java.time.ZonedDateTime;
import java.util.List;

public interface SprintHistoryService {
    Issue addIssueToSprint(Issue issue, Sprint sprint, ZonedDateTime date);
    Issue addIssueToSprint(Integer issueId, Integer sprintId, ZonedDateTime date);
    Issue removeIssueFromSprint(Issue issue, ZonedDateTime date);
    Issue removeIssueFromSprint(Integer issueId, ZonedDateTime date);
    List<SprintBacklogHistory> getIssuesForSprint(Integer sprintId, ZonedDateTime date);
    void deleteHistoryForSprint(Integer sprintId);
    void deleteHistoryForIssue(Integer issueId);
}
