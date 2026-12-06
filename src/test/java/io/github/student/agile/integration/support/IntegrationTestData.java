package io.github.student.agile.integration.support;

import io.github.student.agile.resource.domain.Backlog;
import io.github.student.agile.resource.domain.Comment;
import io.github.student.agile.resource.domain.CommitmentRule;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueStatus;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.domain.dictionary.IssueStatusID;
import io.github.student.agile.resource.domain.dictionary.SprintEventType;
import io.github.student.agile.resource.repository.BacklogRepository;
import io.github.student.agile.resource.repository.CommentRepository;
import io.github.student.agile.resource.repository.CommitmentRuleRepository;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.test.context.TestComponent;

import java.time.ZonedDateTime;

import static io.github.student.agile.builder.CommentBuilder.createCommentEntity;
import static io.github.student.agile.builder.CommitmentRuleBuilder.createRuleEntity;
import static io.github.student.agile.builder.IssueBuilder.createIssueEntity;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createFinishedSprintEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static java.lang.Boolean.FALSE;
import static java.lang.Boolean.TRUE;

/**
 * Stores test data of the controller integration tests through the repositories, in the state the application
 * itself would leave it (e.g. an issue is in the project backlog, both sides of the sprint-issue relation are set).
 *
 * <p>Imported by the test classes with {@code @Import(IntegrationTestData.class)}: {@code TestConfiguration} scans only
 * the production {@code resource} package. Data is stored in the test transaction and rolled back after each test.</p>
 */
@TestComponent
@RequiredArgsConstructor
public class IntegrationTestData {

    /** Fixed moment in the past, so stored dates do not depend on the clock. */
    public static final ZonedDateTime PAST_START = ZonedDateTime.parse("2026-11-02T09:00:00Z");

    private final ProjectRepository projectRepository;
    private final BacklogRepository backlogRepository;
    private final IssueRepository issueRepository;
    private final IssueStatusRepository issueStatusRepository;
    private final SprintRepository sprintRepository;
    private final SprintIssueEventRepository sprintIssueEventRepository;
    private final CommentRepository commentRepository;
    private final CommitmentRuleRepository ruleRepository;
    private final EntityManager entityManager;

    /** A project owned by the current user ({@code UserBuilder.createCurrentLoggedInUser}), who is also its member. */
    public Project project() {
        return projectRepository.save(createProjectEntity());
    }

    public Project project(String name) {
        Project project = createProjectEntity();
        project.setName(name);
        return projectRepository.save(project);
    }

    public IssueStatus status(IssueStatusID status) {
        return issueStatusRepository.findById(status.getStatusID()).orElseThrow();
    }

    /** An issue in the backlog of the project, as {@code createIssue} stores it, with the given status. */
    public Issue backlogIssue(Project project, IssueStatusID status) {
        Issue issue = createIssueEntity();
        issue.setProjectID(project.getId());
        issue.setIssueStatus(status(status));
        issueRepository.save(issue);

        Backlog backlog = project.getBacklog();
        backlog.getIssues().add(issue);
        backlogRepository.save(backlog);
        return issue;
    }

    /** A sprint that has not been started yet. */
    public Sprint plannedSprint(Project project, String name) {
        return saveSprint(createSprintEntity(project, name, FALSE));
    }

    /** A sprint started in the past and still active. */
    public Sprint activeSprint(Project project, String name) {
        Sprint sprint = createSprintEntity(project, name, TRUE);
        sprint.setStartDate(PAST_START);
        sprint.setStartedAt(PAST_START);
        return saveSprint(sprint);
    }

    /** A sprint in the state left by {@code stopSprint}. */
    public Sprint finishedSprint(Project project, String name) {
        Sprint sprint = createFinishedSprintEntity(project);
        sprint.setName(name);
        return saveSprint(sprint);
    }

    /** A backlog issue with the given status, assigned to the sprint (both sides of the relation). */
    public Issue issueInSprint(Sprint sprint, IssueStatusID status) {
        Issue issue = backlogIssue(sprint.getProject(), status);
        issue.setSprint(sprint);
        issueRepository.save(issue);
        sprint.getSprintIssues().add(issue);
        sprintRepository.save(sprint);
        return issue;
    }

    public SprintIssueEvent event(Sprint sprint, Issue issue, SprintEventType type) {
        return sprintIssueEventRepository.save(SprintIssueEvent.builder()
                .sprint(sprint)
                .issueId(issue.getId())
                .eventType(type)
                .estimation(issue.getEstimation())
                .occurredAt(PAST_START)
                .build());
    }

    /** A comment of the given author on the issue. */
    public Comment comment(Issue issue, String body, String authorUuid) {
        Comment comment = commentRepository.save(createCommentEntity(body, authorUuid));
        issue.getComments().add(comment);
        issueRepository.save(issue);
        return comment;
    }

    /** A rule of the Definition of Done of the project. */
    public CommitmentRule rule(Project project, String text) {
        CommitmentRule rule = ruleRepository.save(createRuleEntity(text));
        project.getDod().add(rule);
        projectRepository.save(project);
        return rule;
    }

    /**
     * Writes pending changes to the database. The test transaction is never committed, so errors raised only
     * when a row is written (e.g. {@code @NotNull} validation, foreign keys) appear here, not in the request.
     */
    public void flush() {
        entityManager.flush();
    }

    /** Writes pending changes and empties the persistence context, so the assertions read the stored state. */
    public void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    /**
     * Like {@code createSprint}, only the owning side ({@code Sprint.project}) is set. Adding the sprint to
     * {@code Project.sprints} (cascade ALL) would make Hibernate re-persist a sprint deleted in the same test.
     */
    private Sprint saveSprint(Sprint sprint) {
        return sprintRepository.save(sprint);
    }
}
