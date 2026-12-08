package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.domain.dictionary.SprintIssueEventType;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMPLETED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.REMOVED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.SCOPE_AT_START;
import static java.lang.Boolean.TRUE;

@Component
@RequiredArgsConstructor
public class SprintEventRecorder {

    private static final Set<SprintIssueEventType> SCOPE_ENTRY_TYPES = Set.of(SCOPE_AT_START, ADDED);

    private final SprintIssueEventRepository sprintIssueEventRepository;
    private final Clock clock;

    public void recordScopeAtStart(Sprint sprint) {
        List<SprintIssueEvent> events = sprint.getSprintIssues().stream()
                .flatMap(issue -> scopeEntryEvents(sprint, issue, SCOPE_AT_START, sprint.getStartedAt()))
                .toList();
        sprintIssueEventRepository.saveAll(events);
    }

    public void recordAdded(Issue issue) {
        activeSprintOf(issue).ifPresent(sprint ->
                sprintIssueEventRepository.saveAll(scopeEntryEvents(sprint, issue, ADDED, now()).toList()));
    }

    public void recordRemoved(Issue issue) {
        recordWithEstimationAtEntry(issue, REMOVED);
    }

    public void recordCompleted(Issue issue) {
        recordWithEstimationAtEntry(issue, COMPLETED);
    }

    private void recordWithEstimationAtEntry(Issue issue, SprintIssueEventType type) {
        activeSprintOf(issue).ifPresent(sprint ->
                sprintIssueEventRepository.save(event(sprint, issue, type, estimationAtEntry(sprint, issue), now())));
    }

    private Integer estimationAtEntry(Sprint sprint, Issue issue) {
        Optional<SprintIssueEvent> entry = sprintIssueEventRepository
                .findFirstBySprintIdAndIssueIdAndTypeInOrderByOccurredAtDescIdDesc(sprint.getId(), issue.getId(), SCOPE_ENTRY_TYPES);
        return entry.isPresent() ? entry.get().getEstimation() : issue.getEstimation();
    }

    private static Stream<SprintIssueEvent> scopeEntryEvents(Sprint sprint, Issue issue,
                                                             SprintIssueEventType entryType, ZonedDateTime occurredAt) {
        Stream<SprintIssueEventType> types = issue.isDone() ? Stream.of(entryType, COMPLETED) : Stream.of(entryType);
        return types.map(type -> event(sprint, issue, type, issue.getEstimation(), occurredAt));
    }

    private static Optional<Sprint> activeSprintOf(Issue issue) {
        return Optional.ofNullable(issue.getSprint())
                .filter(sprint -> TRUE.equals(sprint.getActive()));
    }

    private ZonedDateTime now() {
        return ZonedDateTime.now(clock);
    }

    private static SprintIssueEvent event(Sprint sprint, Issue issue, SprintIssueEventType type,
                                          Integer estimation, ZonedDateTime occurredAt) {
        return SprintIssueEvent.builder()
                .sprintId(sprint.getId())
                .issueId(issue.getId())
                .type(type)
                .estimation(estimation)
                .occurredAt(occurredAt)
                .build();
    }
}
