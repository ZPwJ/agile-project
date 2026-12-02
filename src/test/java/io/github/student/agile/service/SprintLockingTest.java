package io.github.student.agile.service;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.domain.dictionary.IssueStatusID;
import io.github.student.agile.resource.domain.dictionary.SprintIssueEventType;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.IssueService;
import io.github.student.agile.resource.service.SprintEventReader;
import io.github.student.agile.resource.service.SprintService;
import io.github.student.agile.resource.service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntity;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.FINISHED_SPRINT_CANNOT_BE_EXTENDED;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.IMPOSSIBLE_ISSUE_STATUS_CHANGE_SPRINT_EMPTY;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_ALREADY_HAS_SPRINT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_NOT_IN_SPRINT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_SPRINT_CHANGED_MEANWHILE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_TESTS;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.TO_DO;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMMITTED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMPLETED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Two real transactions work on one sprint: one is kept open while the other one is started in a second thread.
 * The test continues only when the database reports that the second one waits for a lock, so it does not depend
 * on timing. Not transactional on purpose and with its own database, which makes cleaning up unnecessary.
 */
@SpringBootTest(classes = TestConfiguration.class,
        properties = "spring.datasource.url=jdbc:h2:mem:locking;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=20000")
public class SprintLockingTest {

    // only limits how long a broken test can hang
    private static final Duration LIMIT = Duration.ofSeconds(10);

    @Autowired
    private SprintService sprintService;

    @Autowired
    private IssueService issueService;

    @Autowired
    private SprintEventReader sprintEventReader;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private IssueRepository issueRepository;

    @Autowired
    private IssueStatusRepository issueStatusRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private DataSource dataSource;

    @MockBean
    private UserService userService;

    private ExecutorService secondThread;
    private TransactionTemplate transaction;
    private Project project;

    @BeforeEach
    void setUp() {

        secondThread = Executors.newSingleThreadExecutor();
        transaction = new TransactionTemplate(transactionManager);
        project = projectRepository.save(createProjectEntity());
    }

    @AfterEach
    void tearDown() {
        secondThread.shutdownNow();
    }

    @Test
    public void changeToDoneWaitsForStoppingAndIsRejected() throws Exception {

        //given
        Integer issueID = createIssue(IN_TESTS);
        Integer sprintID = startSprintWith(issueID);

        //when
        Future<?> change = whileSprintIsBeingStopped(() -> issueService.changeIssueStatus(issueID, DONE.getStatusID()));

        //then
        assertEquals(IMPOSSIBLE_ISSUE_STATUS_CHANGE_SPRINT_EMPTY, failureOf(change));
        assertIssue(issueID, TO_DO);
        assertEquals(List.of(COMMITTED), eventTypes(sprintID));
    }

    @Test
    public void stoppingWaitsForCompletionAndEndsAfterIt() throws Exception {

        //given
        Integer firstIssueID = createIssue(IN_TESTS);
        Integer secondIssueID = createIssue(IN_TESTS);
        Integer sprintID = startSprintWith(firstIssueID, secondIssueID);

        //when the second completion happens after stopping has already been requested
        Future<?> stop = transaction.execute(status -> {
            issueService.changeIssueStatus(firstIssueID, DONE.getStatusID());
            Future<?> waiting = startAndAwaitLock(() -> sprintService.stopSprint(project.getId()));
            issueService.changeIssueStatus(secondIssueID, DONE.getStatusID());
            return waiting;
        });
        stop.get(LIMIT.toSeconds(), TimeUnit.SECONDS);

        //then
        assertIssue(firstIssueID, DONE);
        assertIssue(secondIssueID, DONE);
        Sprint sprint = sprintRepository.findById(sprintID).orElseThrow();
        List<SprintIssueEvent> completions = sprintEventReader.findBySprintIDs(List.of(sprintID)).stream()
                .filter(event -> event.getType() == COMPLETED)
                .toList();
        assertEquals(2, completions.size());
        completions.forEach(event -> assertFalse(event.getOccurredAt().isAfter(sprint.getEndedAt()),
                () -> "completed at " + event.getOccurredAt() + " after the end " + sprint.getEndedAt()));
    }

    @Test
    public void addingIssueWaitsForStoppingAndIsRejected() throws Exception {

        //given
        Integer sprintID = startSprintWith(createIssue(TO_DO));
        Integer addedIssueID = createIssue(TO_DO);

        //when
        Future<?> add = whileSprintIsBeingStopped(() -> sprintService.addIssueToSprint(addedIssueID, sprintID));

        //then
        assertEquals(FINISHED_SPRINT_CANNOT_BE_EXTENDED, failureOf(add));
        assertEquals(List.of(COMMITTED), eventTypes(sprintID));
    }

    @Test
    public void removingIssueWaitsForStoppingAndIsRejected() throws Exception {

        //given
        Integer issueID = createIssue(TO_DO);
        Integer sprintID = startSprintWith(issueID);

        //when
        Future<?> remove = whileSprintIsBeingStopped(() -> sprintService.deleteIssueFromSprint(sprintID, issueID));

        //then
        assertEquals(ISSUE_NOT_IN_SPRINT, failureOf(remove));
        assertEquals(List.of(COMMITTED), eventTypes(sprintID));
    }

    @Test
    public void deletingIssueWaitsForStoppingAndRecordsNothing() throws Exception {

        //given
        Integer issueID = createIssue(TO_DO);
        Integer sprintID = startSprintWith(issueID);

        //when
        Future<?> delete = whileSprintIsBeingStopped(() -> issueService.deleteIssue(issueID));
        delete.get(LIMIT.toSeconds(), TimeUnit.SECONDS);

        //then
        assertFalse(issueRepository.existsById(issueID));
        assertEquals(List.of(COMMITTED), eventTypes(sprintID));
    }

    @Test
    public void startingWaitsForAddingAndCommitsTheAddedIssue() throws Exception {

        //given
        Integer plannedIssueID = createIssue(TO_DO);
        Integer addedIssueID = createIssue(TO_DO);
        Integer sprintID = createPlannedSprintWith(plannedIssueID);

        //when
        Future<?> start = transaction.execute(status -> {
            sprintService.addIssueToSprint(addedIssueID, sprintID);
            return startAndAwaitLock(() -> sprintService.startSprint(sprintID));
        });
        start.get(LIMIT.toSeconds(), TimeUnit.SECONDS);

        //then
        assertEquals(Map.of(plannedIssueID, COMMITTED, addedIssueID, COMMITTED), eventTypeByIssue(sprintID));
    }

    @Test
    public void addingWaitsForStartingAndIsRecordedAsAdded() throws Exception {

        //given
        Integer plannedIssueID = createIssue(TO_DO);
        Integer addedIssueID = createIssue(TO_DO);
        Integer sprintID = createPlannedSprintWith(plannedIssueID);

        //when
        Future<?> add = transaction.execute(status -> {
            sprintService.startSprint(sprintID);
            return startAndAwaitLock(() -> sprintService.addIssueToSprint(addedIssueID, sprintID));
        });
        add.get(LIMIT.toSeconds(), TimeUnit.SECONDS);

        //then
        assertEquals(Map.of(plannedIssueID, COMMITTED, addedIssueID, ADDED), eventTypeByIssue(sprintID));
    }

    @Test
    public void addingToPlannedSprintWaitsForAddingToActiveOneAndIsRejected() throws Exception {

        //given
        Integer activeSprintID = startSprintWith(createIssue(TO_DO));
        Integer plannedSprintID = createPlannedSprintWith();
        Integer issueID = createIssue(TO_DO);

        //when
        Future<?> second = whileIssueIsBeingAdded(issueID, activeSprintID,
                () -> sprintService.addIssueToSprint(issueID, plannedSprintID));

        //then
        assertEquals(ISSUE_ALREADY_HAS_SPRINT, failureOf(second));
        assertEquals(activeSprintID, sprintOf(issueID));
        assertEquals(ADDED, eventTypeByIssue(activeSprintID).get(issueID));
        assertEquals(List.of(), eventTypes(plannedSprintID));
    }

    @Test
    public void addingToActiveSprintWaitsForAddingToPlannedOneAndIsRejected() throws Exception {

        //given
        Integer activeSprintID = startSprintWith(createIssue(TO_DO));
        Integer plannedSprintID = createPlannedSprintWith();
        Integer issueID = createIssue(TO_DO);

        //when
        Future<?> second = whileIssueIsBeingAdded(issueID, plannedSprintID,
                () -> sprintService.addIssueToSprint(issueID, activeSprintID));

        //then
        assertEquals(ISSUE_ALREADY_HAS_SPRINT, failureOf(second));
        assertEquals(plannedSprintID, sprintOf(issueID));
        assertEquals(List.of(COMMITTED), eventTypes(activeSprintID));
        assertEquals(List.of(), eventTypes(plannedSprintID));
    }

    @Test
    public void deletingIssueWaitsForAddingAndIsRejected() throws Exception {

        //given
        Integer activeSprintID = startSprintWith(createIssue(TO_DO));
        Integer issueID = createIssue(TO_DO);

        //when
        Future<?> delete = whileIssueIsBeingAdded(issueID, activeSprintID, () -> issueService.deleteIssue(issueID));

        //then
        assertEquals(ISSUE_SPRINT_CHANGED_MEANWHILE, failureOf(delete));
        assertEquals(activeSprintID, sprintOf(issueID));
        assertEquals(ADDED, eventTypeByIssue(activeSprintID).get(issueID));
        assertEquals(List.of(COMMITTED, ADDED), eventTypes(activeSprintID));
    }

    private Future<?> whileIssueIsBeingAdded(Integer issueID, Integer sprintID, Runnable operation) {

        return transaction.execute(status -> {
            sprintService.addIssueToSprint(issueID, sprintID);
            return startAndAwaitLock(operation);
        });
    }

    private Integer sprintOf(Integer issueID) {
        return issueRepository.findById(issueID).orElseThrow().getSprint().getId();
    }

    private Future<?> whileSprintIsBeingStopped(Runnable operation) {

        return transaction.execute(status -> {
            sprintService.stopSprint(project.getId());
            return startAndAwaitLock(operation);
        });
    }

    private Future<?> startAndAwaitLock(Runnable operation) {

        JdbcTemplate monitor = new JdbcTemplate(dataSource);
        Future<?> future = secondThread.submit(operation);
        long deadline = System.nanoTime() + LIMIT.toNanos();
        while (monitor.queryForObject(
                "select count(*) from information_schema.sessions where blocker_id is not null", Integer.class) == 0) {
            assertFalse(future.isDone(), "the second transaction did not wait for the first one");
            assertTrue(System.nanoTime() < deadline, "the second transaction neither finished nor waited");
            Thread.onSpinWait();
        }
        return future;
    }

    private static String failureOf(Future<?> future) {

        ExecutionException exception = assertThrows(ExecutionException.class,
                () -> future.get(LIMIT.toSeconds(), TimeUnit.SECONDS));
        return exception.getCause().getMessage();
    }

    private Integer createIssue(IssueStatusID status) {

        Issue issue = createIssueEntity();
        issue.setProjectID(project.getId());
        issue.setIssueStatus(issueStatusRepository.findById(status.getStatusID()).orElseThrow());
        return issueRepository.save(issue).getId();
    }

    private Integer startSprintWith(Integer... issueIDs) {

        Integer sprintID = createPlannedSprintWith(issueIDs);
        sprintService.startSprint(sprintID);
        return sprintID;
    }

    private Integer createPlannedSprintWith(Integer... issueIDs) {

        Sprint sprint = sprintRepository.save(createSprintEntity(project, Boolean.FALSE));
        for (Integer issueID : issueIDs) {
            Issue issue = issueRepository.findById(issueID).orElseThrow();
            // added without the service, which does not accept every status used here
            issue.setSprint(sprint);
            issueRepository.save(issue);
        }
        return sprint.getId();
    }

    private void assertIssue(Integer issueID, IssueStatusID expectedStatus) {

        Issue issue = issueRepository.findById(issueID).orElseThrow();
        assertEquals(expectedStatus.getStatusID(), issue.getIssueStatus().getId());
        assertNull(issue.getSprint());
    }

    private Map<Integer, SprintIssueEventType> eventTypeByIssue(Integer sprintID) {

        return sprintEventReader.findBySprintIDs(List.of(sprintID)).stream()
                .collect(Collectors.toMap(SprintIssueEvent::getIssueID, SprintIssueEvent::getType));
    }

    private List<SprintIssueEventType> eventTypes(Integer sprintID) {

        return sprintEventReader.findBySprintIDs(List.of(sprintID)).stream()
                .map(SprintIssueEvent::getType)
                .toList();
    }
}
