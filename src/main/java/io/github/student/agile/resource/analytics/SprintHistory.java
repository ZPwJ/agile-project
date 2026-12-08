package io.github.student.agile.resource.analytics;

import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;

import java.util.List;
import java.util.Objects;

import static io.github.student.agile.resource.domain.dictionary.SprintEventType.SCOPE_AT_START;

/**
 * Rules of the sprint event history shared by the sprint metrics and the sprint chart calculators,
 * so the sprint report and the charts use one definition of the history and the same unit.
 */
final class SprintHistory {

    /** Unit of all estimation values in analytics responses, see section 1.2 of {@code docs/sprint-analytics.md}. */
    static final String UNIT = "STORY_POINTS";

    private SprintHistory() {
    }

    /**
     * Events of another sprint mean a bug in the caller (e.g. events of many sprints loaded in one query
     * and not grouped), so they are rejected instead of being silently mixed into the result.
     */
    static void requireEventsOfSprint(Sprint sprint, List<SprintIssueEvent> events) {
        for (SprintIssueEvent event : events) {
            if (event.getSprint() == null || !Objects.equals(event.getSprint().getId(), sprint.getId())) {
                throw new IllegalArgumentException(
                        "Event " + event.getId() + " does not belong to sprint " + sprint.getId());
            }
        }
    }

    /**
     * The history is complete only when the start of the sprint was recorded. A sprint cannot be started
     * without issues, so a recorded start always has at least one {@code SCOPE_AT_START} event. Events without it
     * come from a sprint that was already active when the events started to be recorded.
     */
    static boolean isStartRecorded(List<SprintIssueEvent> events) {
        return events.stream().anyMatch(event -> event.getEventType() == SCOPE_AT_START);
    }

    /** An issue without an estimation adds 0 points. */
    static int points(Integer estimation) {
        return estimation == null ? 0 : estimation;
    }
}
