package io.github.student.agile.service;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.exception.definition.BusinessRuleException;
import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.resource.domain.Backlog;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.domain.dictionary.SprintEventType;
import io.github.student.agile.resource.dto.request.IssueMRO;
import io.github.student.agile.resource.repository.BacklogRepository;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.IssueService;
import io.github.student.agile.resource.service.SprintService;
import io.github.student.agile.resource.service.UserService;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static io.github.student.agile.builder.IssueBuilder.createDefaultIssue;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_ALREADY_FINISHED;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_PROGRESS;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_TESTS;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.COMPLETED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.ESTIMATION_CHANGED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.REMOVED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.SCOPE_AT_START;
import static java.lang.Boolean.FALSE;
import static java.lang.Boolean.TRUE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * Recording of the sprint history ({@link SprintIssueEvent}) by the sprint and issue services.
 */
@SpringBootTest(classes = TestConfiguration.class)
@Transactional
class SprintEventRecordingTest {

    private static final int DEFAULT_ESTIMATION = 13;
    private static final int NEW_ESTIMATION = 8;

    @Autowired
    private SprintService sprintService;

    @Autowired
    private IssueService issueService;

    @Autowired
    private SprintIssueEventRepository eventRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private IssueRepository issueRepository;

    @Autowired
    private IssueStatusRepository issueStatusRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private BacklogRepository backlogRepository;

    @MockBean
    private UserService userService;

    private Project project;

    @BeforeEach
    void setUp() {
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());

        project = projectRepository.save(createProjectEntity());
        Backlog backlog = project.getBacklog();
        backlog.setProject(project);
        backlogRepository.save(backlog);
    }

    // --- SCOPE_AT_START ---

    @Test
    void startSprint_recordsScopeAtStartForEveryIssueAtTheStartMoment() {
        // given
        Sprint sprint = plannedSprint();
        Integer first = issueInSprint(sprint);
        Integer second = issueInSprint(sprint);

        // when
        sprintService.startSprint(sprint.getId());

        // then
        List<SprintIssueEvent> events = events(sprint);
        assertEquals(2, events.size());
        assertTrue(events.stream().allMatch(event -> event.getEventType() == SCOPE_AT_START));
        assertEquals(Set.of(first, second), events.stream().map(SprintIssueEvent::getIssueId).collect(Collectors.toSet()));
        assertTrue(events.stream().allMatch(event -> event.getEstimation() == DEFAULT_ESTIMATION));
        ZonedDateTime startedAt = sprintRepository.findById(sprint.getId()).orElseThrow().getStartedAt();
        assertTrue(events.stream().allMatch(event -> startedAt.isEqual(event.getOccurredAt())),
                "events must have the same time as startedAt");
    }

    @Test
    void startSprint_storesMissingEstimationAsNull() {
        // given
        Sprint sprint = plannedSprint();
        Integer issueId = issueInSprint(sprint);
        Issue issue = issueRepository.findById(issueId).orElseThrow();
        issue.setEstimation(null);
        issueRepository.save(issue);

        // when
        sprintService.startSprint(sprint.getId());

        // then
        assertNull(single(sprint, SCOPE_AT_START).getEstimation());
    }

    // --- ADDED ---

    @Test
    void addIssueToSprint_activeSprint_recordsAdded() {
        // given
        Sprint sprint = activeSprint();
        Integer issueId = createIssue();

        // when
        sprintService.addIssueToSprint(issueId, sprint.getId());

        // then
        SprintIssueEvent added = single(sprint, ADDED);
        assertEquals(issueId, added.getIssueId());
        assertEquals(DEFAULT_ESTIMATION, added.getEstimation());
    }

    @Test
    void addIssueToSprint_notStartedSprint_recordsNoEvent() {
        // given
        Sprint sprint = plannedSprint();

        // when
        sprintService.addIssueToSprint(createIssue(), sprint.getId());

        // then
        assertTrue(events(sprint).isEmpty());
    }

    @Test
    void addIssueToSprint_doneIssue_isRejectedAndRecordsNoEvent() {
        // given
        Sprint sprint = activeSprint();
        Integer issueId = createIssue();
        setStatus(issueId, DONE.getStatusID());

        // when
        assertThrows(BusinessRuleException.class, () -> sprintService.addIssueToSprint(issueId, sprint.getId()));

        // then: no ADDED without a COMPLETED event
        assertTrue(events(sprint).isEmpty());
    }

    // --- REMOVED ---

    @Test
    void deleteIssueFromSprint_activeSprint_recordsRemoved() {
        // given
        Sprint sprint = activeSprint();
        Integer issueId = createIssue();
        sprintService.addIssueToSprint(issueId, sprint.getId());

        // when
        sprintService.deleteIssueFromSprint(sprint.getId(), issueId);

        // then
        SprintIssueEvent removed = single(sprint, REMOVED);
        assertEquals(issueId, removed.getIssueId());
        assertEquals(DEFAULT_ESTIMATION, removed.getEstimation());
    }

    @Test
    void deleteIssueFromSprint_issueNotInSprint_throwsAndRecordsNoEvent() {
        // given: the issue is not in the active sprint
        Sprint sprint = activeSprint();
        Integer issueId = createIssue();

        // when
        assertThrows(ResourceNotFoundException.class, () -> sprintService.deleteIssueFromSprint(sprint.getId(), issueId));

        // then
        assertTrue(events(sprint).isEmpty());
    }

    @Test
    void deleteIssue_inActiveSprint_recordsRemoved() {
        // given
        Sprint sprint = activeSprint();
        Integer issueId = createIssue();
        sprintService.addIssueToSprint(issueId, sprint.getId());

        // when
        issueService.deleteIssue(issueId);

        // then: the event survives the issue
        assertFalse(issueRepository.existsById(issueId));
        assertEquals(issueId, single(sprint, REMOVED).getIssueId());
    }

    @Test
    void deleteIssue_inBacklog_recordsNoEvent() {
        // given
        long eventsBefore = eventRepository.count();
        Integer issueId = createIssue();

        // when
        issueService.deleteIssue(issueId);

        // then
        assertEquals(eventsBefore, eventRepository.count());
    }

    // --- ESTIMATION_CHANGED ---

    @Test
    void updateIssue_estimationChangedInActiveSprint_recordsNewEstimation() {
        // given
        Sprint sprint = activeSprint();
        Integer issueId = createIssue();
        sprintService.addIssueToSprint(issueId, sprint.getId());

        // when
        issueService.updateIssue(update(issueId, NEW_ESTIMATION));

        // then
        SprintIssueEvent changed = single(sprint, ESTIMATION_CHANGED);
        assertEquals(issueId, changed.getIssueId());
        assertEquals(NEW_ESTIMATION, changed.getEstimation());
    }

    @Test
    void updateIssue_estimationRemovedInActiveSprint_recordsNullEstimation() {
        // given
        Sprint sprint = activeSprint();
        Integer issueId = createIssue();
        sprintService.addIssueToSprint(issueId, sprint.getId());

        // when
        issueService.updateIssue(update(issueId, null));

        // then
        assertNull(single(sprint, ESTIMATION_CHANGED).getEstimation());
    }

    @Test
    void updateIssue_sameEstimation_recordsNoEvent() {
        // given: updateIssue always overwrites the estimation, here with the same value
        Sprint sprint = activeSprint();
        Integer issueId = createIssue();
        sprintService.addIssueToSprint(issueId, sprint.getId());

        // when
        IssueMRO update = update(issueId, DEFAULT_ESTIMATION);
        update.setName("Renamed issue");
        issueService.updateIssue(update);

        // then
        assertEquals(List.of(ADDED), types(sprint));
    }

    @Test
    void updateIssue_estimationChangedInNotStartedSprint_recordsNoEvent() {
        // given
        Sprint sprint = plannedSprint();
        Integer issueId = issueInSprint(sprint);

        // when
        issueService.updateIssue(update(issueId, NEW_ESTIMATION));

        // then
        assertTrue(events(sprint).isEmpty());
    }

    // --- COMPLETED ---

    @Test
    void changeIssueStatus_toDone_recordsCompletedWithEstimation() {
        // given
        Sprint sprint = activeSprint();
        Integer issueId = createIssue();
        sprintService.addIssueToSprint(issueId, sprint.getId());
        setStatus(issueId, IN_TESTS.getStatusID());

        // when
        issueService.changeIssueStatus(issueId, DONE.getStatusID());

        // then
        SprintIssueEvent completed = single(sprint, COMPLETED);
        assertEquals(issueId, completed.getIssueId());
        assertEquals(DEFAULT_ESTIMATION, completed.getEstimation());
    }

    @Test
    void changeIssueStatus_toOtherStatus_recordsNoEvent() {
        // given
        Sprint sprint = activeSprint();
        Integer issueId = createIssue();
        sprintService.addIssueToSprint(issueId, sprint.getId());

        // when
        issueService.changeIssueStatus(issueId, IN_PROGRESS.getStatusID());

        // then
        assertEquals(List.of(ADDED), types(sprint));
    }

    // --- stop and finished sprint ---

    @Test
    void stopSprint_recordsNoRemovedEvents() {
        // given: a started sprint with a done and an uncompleted issue
        Sprint sprint = plannedSprint();
        Integer done = issueInSprint(sprint);
        issueInSprint(sprint);
        sprintService.startSprint(sprint.getId());
        setStatus(done, IN_TESTS.getStatusID());
        issueService.changeIssueStatus(done, DONE.getStatusID());

        // when
        sprintService.stopSprint(project.getId());

        // then: only the start and the completion are in the history
        assertEquals(List.of(SCOPE_AT_START, SCOPE_AT_START, COMPLETED), types(sprint));
    }

    @Test
    void finishedSprint_recordsNoEvents() {
        // given
        Sprint sprint = plannedSprint();
        Integer issueId = issueInSprint(sprint);
        sprintService.startSprint(sprint.getId());
        sprintService.stopSprint(project.getId());
        long eventsAfterStop = events(sprint).size();
        Sprint finished = sprintRepository.findById(sprint.getId()).orElseThrow();
        assertEquals(FALSE, finished.getActive());

        // when: the issue is unassigned now, so it is changed; adding it back to the finished sprint is rejected
        issueService.updateIssue(update(issueId, NEW_ESTIMATION));
        Exception exception = assertThrows(BusinessRuleException.class, () -> sprintService.addIssueToSprint(issueId, sprint.getId()));

        // then
        assertEquals(SPRINT_ALREADY_FINISHED, exception.getMessage());
        assertEquals(eventsAfterStop, events(sprint).size());
    }

    @Test
    void deleteSprint_withHistory_deletesItsEvents() {
        // given
        Sprint sprint = activeSprint();
        Integer issueId = createIssue();
        sprintService.addIssueToSprint(issueId, sprint.getId());

        // when
        sprintService.deleteSprint(sprint.getId());

        // then
        assertFalse(sprintRepository.existsById(sprint.getId()));
        assertTrue(events(sprint).isEmpty());
    }

    // --- helpers ---

    private Sprint plannedSprint() {
        return sprintRepository.save(createSprintEntity(project, FALSE));
    }

    private Sprint activeSprint() {
        return sprintRepository.save(createSprintEntity(project, TRUE));
    }

    private Integer createIssue() {
        return issueService.createIssue(createDefaultIssue(project.getId())).getIssueID();
    }

    private Integer issueInSprint(Sprint sprint) {
        Integer issueId = createIssue();
        sprintService.addIssueToSprint(issueId, sprint.getId());
        return issueId;
    }

    private IssueMRO update(Integer issueId, Integer estimation) {
        IssueMRO update = createDefaultIssue(project.getId());
        update.setIssueID(issueId);
        update.setEstimation(estimation);
        return update;
    }

    private void setStatus(Integer issueId, Integer statusId) {
        Issue issue = issueRepository.findById(issueId).orElseThrow();
        issue.setIssueStatus(issueStatusRepository.findById(statusId).orElseThrow());
        issueRepository.save(issue);
    }

    private List<SprintIssueEvent> events(Sprint sprint) {
        return eventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId());
    }

    private List<SprintEventType> types(Sprint sprint) {
        return events(sprint).stream().map(SprintIssueEvent::getEventType).toList();
    }

    /** The only event of the given type in the sprint history. */
    private SprintIssueEvent single(Sprint sprint, SprintEventType type) {
        List<SprintIssueEvent> ofType = events(sprint).stream()
                .filter(event -> event.getEventType() == type)
                .toList();
        assertEquals(1, ofType.size(), "expected exactly one " + type + " event, got " + types(sprint));
        return ofType.get(0);
    }
}
