package io.github.student.agile.resource.analytics;

import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.domain.dictionary.SprintEventType;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.Collection;

import static io.github.student.agile.resource.domain.dictionary.SprintEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.COMPLETED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.ESTIMATION_CHANGED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.REMOVED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.SCOPE_AT_START;
import static java.lang.Boolean.TRUE;

/**
 * Records the history of an active sprint as {@link SprintIssueEvent} entries.
 *
 * <p>Events are recorded <b>only for an active sprint</b>: calls for a sprint that has not been started,
 * has already finished or is {@code null} are ignored, so callers do not have to check it.
 * Every event stores the issue estimation at the moment of the event.</p>
 *
 * <p>Unassigning issues when a sprint stops is not a scope change, so {@code stopSprint} does not call
 * {@link #recordRemoved(Sprint, Issue)}.</p>
 */
@Component
@RequiredArgsConstructor
public class SprintEventRecorder {

    private final SprintIssueEventRepository eventRepository;
    private final Clock clock;

    /**
     * Records a {@code SCOPE_AT_START} event for every issue of a sprint that has just been started.
     *
     * @param startedAt the moment of the start, the same as {@code Sprint.startedAt},
     *                  so the first chart point (taken at {@code startedAt}) contains the whole initial scope
     */
    public void recordSprintStart(Sprint sprint, Collection<Issue> issues, ZonedDateTime startedAt) {
        if (!isActive(sprint)) {
            return;
        }
        eventRepository.saveAll(issues.stream()
                .map(issue -> event(sprint, issue, SCOPE_AT_START, startedAt))
                .toList());
    }

    /** The issue was added to the sprint. */
    public void recordAdded(Sprint sprint, Issue issue) {
        record(sprint, issue, ADDED);
    }

    /** The issue was removed from the sprint or deleted. */
    public void recordRemoved(Sprint sprint, Issue issue) {
        record(sprint, issue, REMOVED);
    }

    /** The estimation of the issue changed; the event stores the new value. */
    public void recordEstimationChanged(Sprint sprint, Issue issue) {
        record(sprint, issue, ESTIMATION_CHANGED);
    }

    /** The issue reached the status {@code DONE}. */
    public void recordCompleted(Sprint sprint, Issue issue) {
        record(sprint, issue, COMPLETED);
    }

    private void record(Sprint sprint, Issue issue, SprintEventType type) {
        if (!isActive(sprint)) {
            return;
        }
        eventRepository.save(event(sprint, issue, type, ZonedDateTime.now(clock)));
    }

    private static boolean isActive(Sprint sprint) {
        return sprint != null && TRUE.equals(sprint.getActive());
    }

    private static SprintIssueEvent event(Sprint sprint, Issue issue, SprintEventType type, ZonedDateTime occurredAt) {
        return SprintIssueEvent.builder()
                .sprint(sprint)
                .issueId(issue.getId())
                .eventType(type)
                .estimation(issue.getEstimation())
                .occurredAt(occurredAt)
                .build();
    }
}
