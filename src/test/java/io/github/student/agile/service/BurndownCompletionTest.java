package io.github.student.agile.service;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.domain.BurndownPoint;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.request.IssueMRO;
import io.github.student.agile.resource.repository.BurndownPointRepository;
import io.github.student.agile.resource.repository.BurndownScopeRepository;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.IssueService;
import io.github.student.agile.resource.service.SprintService;
import io.github.student.agile.resource.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithSprint;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes = TestConfiguration.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class BurndownCompletionTest {
    @Autowired private IssueService issueService;
    @Autowired private SprintService sprintService;
    @Autowired private IssueRepository issueRepository;
    @Autowired private SprintRepository sprintRepository;
    @Autowired private ProjectRepository projectRepository;
    @Autowired private IssueStatusRepository statusRepository;
    @Autowired private BurndownScopeRepository scopeRepository;
    @Autowired private BurndownPointRepository pointRepository;
    @Autowired private PlatformTransactionManager transactionManager;
    @MockBean private UserService userService;

    private TransactionTemplate tx;
    private Integer sprintId;
    private Integer projectId;
    private Integer firstId;
    private Integer secondId;

    @BeforeEach
    void setUp() {
        tx = new TransactionTemplate(transactionManager);
        tx.executeWithoutResult(status -> {
            Project project = projectRepository.save(createProjectEntity());
            projectId = project.getId();
            Sprint sprint = sprintRepository.save(createSprintEntity(project, false));
            sprintId = sprint.getId();
            firstId = addIssue(sprint, 3);
            secondId = addIssue(sprint, 5);
            sprintService.startSprint(sprintId);
        });
    }

    private Integer addIssue(Sprint sprint, Integer estimation) {
        Issue issue = createIssueEntityWithSprint(sprint);
        issue.setProjectID(projectId);
        issue.setEstimation(estimation);
        issue.setIssueStatus(statusRepository.findById(IN_TESTS.getStatusID()).orElseThrow());
        issue = issueRepository.save(issue);
        sprint.getSprintIssues().add(issue);
        return issue.getId();
    }

    private List<BurndownPoint> points() {
        return pointRepository.findAllBySprintIdOrderByTimestampAscIdAsc(sprintId);
    }

    private List<Long> remaining() {
        return points().stream().map(BurndownPoint::getRemaining).toList();
    }

    private void complete(Integer id) {
        issueService.changeIssueStatus(id, DONE.getStatusID());
    }

    @Test
    void completionsProduceOrderedPointsAndCannotBeRepeated() {
        complete(firstId);
        complete(secondId);
        assertThrows(RuntimeException.class, () -> complete(firstId));
        assertThrows(RuntimeException.class, () -> issueService.changeIssueStatus(secondId, IN_PROGRESS.getStatusID()));
        List<BurndownPoint> points = points();
        assertEquals(List.of(8L, 5L, 0L), remaining());
        for (int i = 1; i < points.size(); i++) {
            BurndownPoint previous = points.get(i - 1);
            BurndownPoint current = points.get(i);
            assertFalse(current.getTimestamp().toInstant().isBefore(previous.getTimestamp().toInstant()));
            if (current.getTimestamp().toInstant().equals(previous.getTimestamp().toInstant())) {
                assertTrue(current.getId() > previous.getId());
            }
        }
    }

    @Test
    void changingEstimationDoesNotChangeFrozenDeduction() {
        issueService.updateIssue(IssueMRO.builder().issueID(firstId).name("Updated")
                .description("Updated").estimation(100).build());
        complete(firstId);
        assertEquals(3, scopeRepository.findBySprintIdAndIssueId(sprintId, firstId).orElseThrow().getEstimation());
        assertEquals(List.of(8L, 5L), remaining());
    }

    @Test
    void addedAndDetachedIssuesDoNotChangeScopeOrPoints() {
        Integer lateId = tx.execute(status -> {
            Issue issue = createIssueEntityWithSprint(null);
            issue.setProjectID(projectId);
            issue.setEstimation(7);
            issue.setIssueStatus(statusRepository.findById(IN_TESTS.getStatusID()).orElseThrow());
            return issueRepository.save(issue).getId();
        });
        sprintService.addIssueToSprint(lateId, sprintId);
        complete(lateId);
        sprintService.deleteIssueFromSprint(sprintId, firstId);
        assertThrows(RuntimeException.class, () -> complete(firstId));
        assertEquals(List.of(8L), remaining());
        assertEquals(2, scopeRepository.findAllBySprintId(sprintId).size());
        sprintService.addIssueToSprint(firstId, sprintId);
        complete(firstId);
        assertEquals(List.of(8L, 5L), remaining());
    }

    @Test
    void initialIssueCannotBeDeletedEvenAfterDetachment() {
        sprintService.deleteIssueFromSprint(sprintId, firstId);
        assertThrows(IllegalStateException.class, () -> issueService.deleteIssue(firstId));
        assertTrue(issueRepository.existsById(firstId));
        assertEquals(List.of(8L), remaining());
    }

    @Test
    void rollbackRevertsBothStatusAndPoint() {
        tx.executeWithoutResult(status -> {
            complete(firstId);
            assertEquals(List.of(8L, 5L), remaining());
            status.setRollbackOnly();
        });
        assertEquals(IN_TESTS.getStatusID(), issueRepository.findById(firstId).orElseThrow().getIssueStatus().getId());
        assertEquals(List.of(8L), remaining());
        complete(firstId);
        assertEquals(List.of(8L, 5L), remaining());
    }

    @Test
    void concurrentCompletionsInSeparateTransactionsDoNotLoseDeductions() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<?> first = executor.submit(() -> concurrentComplete(firstId, ready, start));
            Future<?> second = executor.submit(() -> concurrentComplete(secondId, ready, start));
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            first.get(20, TimeUnit.SECONDS);
            second.get(20, TimeUnit.SECONDS);
        } finally {
            start.countDown();
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS));
        }
        List<Long> values = remaining();
        assertEquals(3, values.size());
        assertEquals(8L, values.get(0));
        assertTrue(values.get(1) == 3L || values.get(1) == 5L);
        assertEquals(0L, values.get(2));
        assertEquals(DONE.getStatusID(), issueRepository.findById(firstId).orElseThrow().getIssueStatus().getId());
        assertEquals(DONE.getStatusID(), issueRepository.findById(secondId).orElseThrow().getIssueStatus().getId());
    }

    private void concurrentComplete(Integer id, CountDownLatch ready, CountDownLatch start) {
        tx.executeWithoutResult(status -> {
            ready.countDown();
            try {
                if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Timed out waiting for start");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
            complete(id);
        });
    }
}