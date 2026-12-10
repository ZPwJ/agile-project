
package io.github.student.agile.config.demo;

import io.github.student.agile.analytics.domain.SprintEvent;
import io.github.student.agile.analytics.domain.SprintEventType;
import io.github.student.agile.analytics.repository.SprintEventRepository;
import io.github.student.agile.resource.domain.Backlog;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssuePriority;
import io.github.student.agile.resource.domain.IssueStatus;
import io.github.student.agile.resource.domain.IssueType;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.dictionary.IssuePriorityID;
import io.github.student.agile.resource.domain.dictionary.IssueStatusID;
import io.github.student.agile.resource.domain.dictionary.IssueTypeID;
import io.github.student.agile.resource.repository.BacklogRepository;
import io.github.student.agile.resource.repository.IssuePriorityRepository;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.IssueTypeRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Component
@Profile("demo")
@RequiredArgsConstructor
public class DemoDataInitializer implements CommandLineRunner {

    private static final String PROJECT_NAME = "Agile Analytics Demo";

    private final ProjectRepository projectRepository;
    private final SprintRepository sprintRepository;
    private final IssueRepository issueRepository;
    private final BacklogRepository backlogRepository;
    private final IssueStatusRepository issueStatusRepository;
    private final IssueTypeRepository issueTypeRepository;
    private final IssuePriorityRepository issuePriorityRepository;
    private final SprintEventRepository sprintEventRepository;

    @Value("${app.demo.owner-username}")
    private String ownerUsername;

    @Override
    @Transactional
    public void run(String... args) {

        if (ownerUsername == null || ownerUsername.isBlank()) {
            throw new IllegalStateException(
                    "Property app.demo.owner-username must be configured."
            );
        }

        if (projectRepository.existsByNameAndProjectOwner(
                PROJECT_NAME, ownerUsername)) {
            System.out.println(
                    "Demo project already exists. Skipping initialization."
            );
            return;
        }

        IssueStatus toDo = status(IssueStatusID.TO_DO);
        IssueStatus inProgress = status(IssueStatusID.IN_PROGRESS);
        IssueStatus codeReview = status(IssueStatusID.CODE_REVIEW);
        IssueStatus inTests = status(IssueStatusID.IN_TESTS);
        IssueStatus done = status(IssueStatusID.DONE);

        IssueType userStory = issueTypeRepository.findById(
                IssueTypeID.USER_STORY.getTypeID()).orElseThrow();

        IssueType bug = issueTypeRepository.findById(
                IssueTypeID.BUG.getTypeID()).orElseThrow();

        IssuePriority high = priority(IssuePriorityID.HIGH);
        IssuePriority medium = priority(IssuePriorityID.MEDIUM);
        IssuePriority low = priority(IssuePriorityID.LOW);

        Backlog backlog = new Backlog();

        Project project = Project.builder()
                .name(PROJECT_NAME)
                .description("Demonstracyjny projekt analityki sprintów.")
                .projectGoal("Prezentacja raportów, burndown i burnup.")
                .projectOwner(ownerUsername)
                .userIDs(new HashSet<>(Set.of(ownerUsername)))
                .backlog(backlog)
                .build();

        backlog.setProject(project);
        project = projectRepository.save(project);

        Instant now = Instant.now()
                .truncatedTo(java.time.temporal.ChronoUnit.MILLIS);

        Sprint finished = createSprint(
                project,
                "Development Demo",
                now.minusSeconds(14L * 86400),
                now.minusSeconds(8L * 86400),
                false,
                true
        );

        Sprint active = createSprint(
                project,
                "Implementation Demo",
                now.minusSeconds(5L * 86400),
                null,
                true,
                false
        );

        Sprint planned = createSprint(
                project,
                "Backlog Demo",
                now.plusSeconds(3L * 86400),
                null,
                false,
                false
        );

        sprintRepository.saveAll(List.of(finished, active, planned));

        List<Issue> finishedIssues = new ArrayList<>();

        finishedIssues.add(createIssue(
                project, finished,
                "Implementacja logowania",
                5, done, userStory, high));

        finishedIssues.add(createIssue(
                project, finished,
                "Walidacja formularzy",
                3, done, userStory, medium));

        finishedIssues.add(createIssue(
                project, finished,
                "Poprawa obsługi błędów",
                8, done, bug, high));

        finishedIssues.add(createIssue(
                project, finished,
                "Aktualizacja dokumentacji",
                5, toDo, userStory, low));

        finishedIssues.add(createIssue(
                project, finished,
                "Testy integracyjne",
                3, inProgress, userStory, medium));

        List<Issue> activeIssues = new ArrayList<>();

        activeIssues.add(createIssue(
                project, active,
                "Implementacja raportu sprintu",
                8, done, userStory, high));

        activeIssues.add(createIssue(
                project, active,
                "Eksport danych CSV",
                5, done, userStory, medium));

        activeIssues.add(createIssue(
                project, active,
                "Wykres burndown",
                5, inTests, userStory, high));

        activeIssues.add(createIssue(
                project, active,
                "Wykres burnup",
                5, codeReview, userStory, medium));

        activeIssues.add(createIssue(
                project, active,
                "Obsługa wyjątków",
                3, inProgress, bug, high));

        activeIssues.add(createIssue(
                project, active,
                "Testy API",
                null, toDo, userStory, low));

        List<Issue> backlogIssues = new ArrayList<>();

        backlogIssues.add(createIssue(
                project, null,
                "Powiadomienia użytkownika",
                3, toDo, userStory, medium));

        backlogIssues.add(createIssue(
                project, null,
                "Filtrowanie raportów",
                5, toDo, userStory, low));

        backlogIssues.add(createIssue(
                project, null,
                "Optymalizacja zapytań",
                8, toDo, bug, high));

        // Unfinished issues return to the backlog after sprint completion.
        for (int i = 3; i < finishedIssues.size(); i++) {
            Issue issue = finishedIssues.get(i);

            issue.setSprint(null);
            issue.setIssueStatus(toDo);

            finished.getSprintIssues().remove(issue);
            backlog.getIssues().add(issue);
        }

        issueRepository.saveAll(finishedIssues);
        issueRepository.saveAll(activeIssues);
        issueRepository.saveAll(backlogIssues);

        backlogRepository.save(backlog);

        recordFinishedHistory(finished, finishedIssues);
        recordActiveHistory(active, activeIssues);

        sprintEventRepository.flush();

        System.out.println("Demo project initialized successfully.");
        System.out.println("Project ID: " + project.getId());
    }

    private Sprint createSprint(
            Project project,
            String name,
            Instant start,
            Instant end,
            boolean active,
            boolean done) {

        return Sprint.builder()
                .name(name)
                .project(project)
                .startDate(toZonedDateTime(start))
                .endDate(end == null ? null : toZonedDateTime(end))
                .active(active)
                .isDone(done)
                .sprintGoal("Demonstracja funkcjonalności analitycznych.")
                .sprintIssues(new LinkedHashSet<>())
                .build();
    }

    private Issue createIssue(
            Project project,
            Sprint sprint,
            String name,
            Integer estimation,
            IssueStatus status,
            IssueType type,
            IssuePriority priority) {

        Issue issue = Issue.builder()
                .name(name)
                .description("Zadanie demonstracyjne: " + name)
                .estimation(estimation)
                .projectID(project.getId())
                .reporterID(ownerUsername)
                .assigneeID(ownerUsername)
                .issueStatus(status)
                .issueType(type)
                .issuePriority(priority)
                .sprint(sprint)
                .build();

        project.getBacklog().getIssues().add(issue);

        if (sprint != null) {
            sprint.getSprintIssues().add(issue);
        }

        return issueRepository.save(issue);
    }

    private void recordFinishedHistory(
            Sprint sprint,
            List<Issue> issues) {

        Instant start = sprint.getStartDate().toInstant();

        List<SprintEvent> events = new ArrayList<>();

        for (Issue issue : issues) {
            events.add(event(
                    sprint, issue, SprintEventType.ADDED,
                    issue.getEstimation(), start));
        }

        events.add(event(sprint, issues.get(0),
                SprintEventType.COMPLETED, 5,
                start.plusSeconds(86400)));

        events.add(event(sprint, issues.get(1),
                SprintEventType.COMPLETED, 3,
                start.plusSeconds(2L * 86400)));

        events.add(event(sprint, issues.get(2),
                SprintEventType.ESTIMATION_CHANGED, 8,
                start.plusSeconds(2L * 86400)));

        events.add(event(sprint, issues.get(2),
                SprintEventType.COMPLETED, 8,
                start.plusSeconds(3L * 86400)));

        events.add(event(sprint, issues.get(3),
                SprintEventType.STATUS_CHANGED, 5,
                start.plusSeconds(4L * 86400)));

        events.add(event(sprint, issues.get(4),
                SprintEventType.STATUS_CHANGED, 3,
                start.plusSeconds(5L * 86400)));

        sprintEventRepository.saveAll(events);
    }

    private void recordActiveHistory(
            Sprint sprint,
            List<Issue> issues) {

        Instant start = sprint.getStartDate().toInstant();

        List<SprintEvent> events = new ArrayList<>();

        for (Issue issue : issues) {
            Integer initialEstimation = issue == issues.get(3)
                    ? Integer.valueOf(5)
                    : issue.getEstimation();

            events.add(event(
                    sprint, issue, SprintEventType.ADDED,
                    initialEstimation, start));
        }

        events.add(event(sprint, issues.get(0),
                SprintEventType.COMPLETED, 8,
                start.plusSeconds(86400)));

        events.add(event(sprint, issues.get(1),
                SprintEventType.COMPLETED, 5,
                start.plusSeconds(2L * 86400)));

        events.add(event(sprint, issues.get(2),
                SprintEventType.STATUS_CHANGED, 8,
                start.plusSeconds(3L * 86400)));

        // The original estimation is 5, so this is a real scope change.
        events.add(event(sprint, issues.get(3),
                SprintEventType.ESTIMATION_CHANGED, 8,
                start.plusSeconds(4L * 86400)));

        events.add(event(sprint, issues.get(3),
                SprintEventType.STATUS_CHANGED, 8,
                start.plusSeconds(4L * 86400 + 3600)));

        sprintEventRepository.saveAll(events);
    }

    private SprintEvent event(
            Sprint sprint,
            Issue issue,
            SprintEventType type,
            Integer estimation,
            Instant timestamp) {

        return SprintEvent.builder()
                .sprintId(sprint.getId())
                .issueId(issue.getId())
                .type(type)
                .estimation(estimation)
                .occurredAt(timestamp)
                .build();
    }

    private IssueStatus status(IssueStatusID id) {
        return issueStatusRepository.findById(id.getStatusID())
                .orElseThrow();
    }

    private IssuePriority priority(IssuePriorityID id) {
        return issuePriorityRepository.findById(id.getPriorityID())
                .orElseThrow();
    }

    private ZonedDateTime toZonedDateTime(Instant instant) {
        return instant == null ? null : instant.atZone(ZoneOffset.UTC);
    }
}
