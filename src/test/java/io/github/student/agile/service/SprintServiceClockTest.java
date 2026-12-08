package io.github.student.agile.service;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.domain.Backlog;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.domain.dictionary.SprintEventType;
import io.github.student.agile.resource.repository.BacklogRepository;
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
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;

import static io.github.student.agile.builder.IssueBuilder.createDefaultIssue;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintEventType.SCOPE_AT_START;
import static java.lang.Boolean.FALSE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.when;

/**
 * {@code startSprint} and {@code stopSprint} take the time from the {@link Clock} bean,
 * the same one the event recorder uses, so the sprint dates and its events share one time source (UTC).
 */
@SpringBootTest(classes = {TestConfiguration.class, SprintServiceClockTest.FixedClockConfiguration.class})
@Transactional
class SprintServiceClockTest {

    /** A moment in the past, so a mix-up with the system time would put events in the wrong order. */
    private static final Instant FIXED_NOW = Instant.parse("2026-11-02T09:00:00Z");

    @org.springframework.boot.test.context.TestConfiguration
    static class FixedClockConfiguration {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        }
    }

    @Autowired
    private SprintService sprintService;

    @Autowired
    private IssueService issueService;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private SprintIssueEventRepository eventRepository;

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

    @Test
    void startSprint_takesStartedAtAndScopeAtStartTimeFromClockInUtc() {
        // given
        Sprint sprint = plannedSprintWithIssue();

        // when
        sprintService.startSprint(sprint.getId());

        // then
        ZonedDateTime startedAt = sprintRepository.findById(sprint.getId()).orElseThrow().getStartedAt();
        assertEquals(FIXED_NOW, startedAt.toInstant());
        assertEquals(ZoneOffset.UTC, startedAt.getOffset());
        assertEquals(FIXED_NOW, eventOfType(sprint, SCOPE_AT_START).getOccurredAt().toInstant());
    }

    @Test
    void startSprint_scopeAtStartIsNotLaterThanEventsDuringTheSprint() {
        // given
        Sprint sprint = plannedSprintWithIssue();
        sprintService.startSprint(sprint.getId());

        // when
        sprintService.addIssueToSprint(createIssue(), sprint.getId());

        // then
        ZonedDateTime scopeAtStart = eventOfType(sprint, SCOPE_AT_START).getOccurredAt();
        ZonedDateTime added = eventOfType(sprint, ADDED).getOccurredAt();
        assertFalse(scopeAtStart.isAfter(added), "SCOPE_AT_START " + scopeAtStart + " is after ADDED " + added);
    }

    @Test
    void stopSprint_takesEndDateFromClockInUtc() {
        // given
        Sprint sprint = plannedSprintWithIssue();
        sprintService.startSprint(sprint.getId());

        // when
        sprintService.stopSprint(project.getId());

        // then
        ZonedDateTime endDate = sprintRepository.findById(sprint.getId()).orElseThrow().getEndDate();
        assertEquals(FIXED_NOW, endDate.toInstant());
        assertEquals(ZoneOffset.UTC, endDate.getOffset());
    }

    private Sprint plannedSprintWithIssue() {
        Sprint sprint = sprintRepository.save(createSprintEntity(project, FALSE));
        sprintService.addIssueToSprint(createIssue(), sprint.getId());
        return sprint;
    }

    private Integer createIssue() {
        return issueService.createIssue(createDefaultIssue(project.getId())).getIssueID();
    }

    private SprintIssueEvent eventOfType(Sprint sprint, SprintEventType type) {
        List<SprintIssueEvent> ofType = eventRepository.findAllBySprintIdOrderByOccurredAtAscIdAsc(sprint.getId()).stream()
                .filter(event -> event.getEventType() == type)
                .toList();
        assertEquals(1, ofType.size(), "expected exactly one " + type + " event");
        return ofType.get(0);
    }
}
