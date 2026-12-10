package io.github.student.agile.analytics.service;

import io.github.student.agile.analytics.domain.SprintEvent;
import io.github.student.agile.analytics.domain.SprintEventType;
import io.github.student.agile.analytics.repository.SprintEventRepository;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Sprint;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;

@Service
@RequiredArgsConstructor
public class SprintEventRecorder {

    private final SprintEventRepository sprintEventRepository;
    private final Clock clock;

    public void recordSprintStarted(Sprint sprint, Instant startedAt, Set<Issue> sprintIssues) {
        if (sprint == null || sprint.getId() == null || sprintIssues == null || sprintIssues.isEmpty()) {
            return;
        }
        Instant timestamp = startedAt.truncatedTo(ChronoUnit.MILLIS);
        List<SprintEvent> events = new ArrayList<>();

        for (Issue issue : sprintIssues) {
            if (issue == null || issue.getId() == null) {
                continue;
            }
            events.add(buildEvent(sprint.getId(), issue.getId(), SprintEventType.ADDED, issue.getEstimation(), timestamp));
            if (isDone(issue)) {
                events.add(buildEvent(sprint.getId(), issue.getId(), SprintEventType.COMPLETED, issue.getEstimation(), timestamp));
            }
        }

        if (!events.isEmpty()) {
            sprintEventRepository.saveAll(events);
        }
    }

    public void recordIssueAdded(Sprint sprint, Issue issue) {
        if (!isSprintActive(sprint) || issue == null || issue.getId() == null) {
            return;
        }
        Instant timestamp = nowMillis();
        List<SprintEvent> events = new ArrayList<>(2);
        events.add(buildEvent(sprint.getId(), issue.getId(), SprintEventType.ADDED, issue.getEstimation(), timestamp));
        if (isDone(issue)) {
            events.add(buildEvent(sprint.getId(), issue.getId(), SprintEventType.COMPLETED, issue.getEstimation(), timestamp));
        }
        sprintEventRepository.saveAll(events);
    }

    public void recordIssueRemoved(Sprint sprint, Issue issue) {
        if (!isSprintActive(sprint) || issue == null || issue.getId() == null) {
            return;
        }
        sprintEventRepository.save(
                buildEvent(sprint.getId(), issue.getId(), SprintEventType.REMOVED, issue.getEstimation(), nowMillis())
        );
    }

    public void recordEstimationChanged(Sprint sprint, Issue issue, Integer previousEstimation, Integer newEstimation) {
        if (!isSprintActive(sprint) || issue == null || issue.getId() == null) {
            return;
        }
        if (Objects.equals(previousEstimation, newEstimation)) {
            return;
        }
        sprintEventRepository.save(
                buildEvent(sprint.getId(), issue.getId(), SprintEventType.ESTIMATION_CHANGED, newEstimation, nowMillis())
        );
    }

    public void recordStatusChanged(Sprint sprint, Issue issue, Integer newStatusId) {
        if (!isSprintActive(sprint) || issue == null || issue.getId() == null || newStatusId == null) {
            return;
        }
        SprintEventType eventType = DONE.getStatusID().equals(newStatusId)
                ? SprintEventType.COMPLETED
                : SprintEventType.STATUS_CHANGED;

        sprintEventRepository.save(
                buildEvent(sprint.getId(), issue.getId(), eventType, issue.getEstimation(), nowMillis())
        );
    }

    private SprintEvent buildEvent(
            Integer sprintId,
            Integer issueId,
            SprintEventType type,
            Integer estimation,
            Instant occurredAt) {
        return SprintEvent.builder()
                .sprintId(sprintId)
                .issueId(issueId)
                .type(type)
                .estimation(estimation)
                .occurredAt(occurredAt)
                .build();
    }

    private Instant nowMillis() {
        return clock.instant().truncatedTo(ChronoUnit.MILLIS);
    }

    private boolean isSprintActive(Sprint sprint) {
        return sprint != null && sprint.getId() != null && Boolean.TRUE.equals(sprint.getActive());
    }

    private boolean isDone(Issue issue) {
        return issue.getIssueStatus() != null && DONE.getStatusID().equals(issue.getIssueStatus().getId());
    }
}