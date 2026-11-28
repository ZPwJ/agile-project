package io.github.student.agile.service;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.domain.BurndownPoint;
import io.github.student.agile.resource.domain.BurndownScope;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.repository.BurndownPointRepository;
import io.github.student.agile.resource.repository.BurndownScopeRepository;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.SprintService;
import io.github.student.agile.resource.service.UserService;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithSprint;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes = TestConfiguration.class)
@Transactional
class BurndownStartTest {

    @Autowired private SprintService sprintService;
    @Autowired private SprintRepository sprintRepository;
    @Autowired private ProjectRepository projectRepository;
    @Autowired private IssueRepository issueRepository;
    @Autowired private IssueStatusRepository issueStatusRepository;
    @Autowired private BurndownScopeRepository scopeRepository;
    @Autowired private BurndownPointRepository pointRepository;
    @Autowired private EntityManager entityManager;
    @MockBean private UserService userService;

    private Sprint sprint;

    @BeforeEach
    void setUp() {
        Project project = projectRepository.save(createProjectEntity());
        sprint = createSprintEntity(project, false);
        sprint.setStartDate(ZonedDateTime.now().minusDays(5));
        sprint = sprintRepository.save(sprint);
    }

    private Issue addIssue(Integer estimation, boolean done) {
        Issue issue = createIssueEntityWithSprint(sprint);
        issue.setEstimation(estimation);
        if (done) {
            issue.setIssueStatus(issueStatusRepository.findById(DONE.getStatusID()).orElseThrow());
        }
        issue = issueRepository.save(issue);
        sprint.getSprintIssues().add(issue);
        return issue;
    }

    @Test
    void startFreezesScopeAndRecordsActualTimeAndInitialPoint() {
        Issue first = addIssue(3, false);
        Issue second = addIssue(5, false);
        ZonedDateTime planned = sprint.getStartDate();
        ZonedDateTime before = ZonedDateTime.now();
        sprintService.startSprint(sprint.getId());
        ZonedDateTime after = ZonedDateTime.now();
        first.setEstimation(100);
        issueRepository.saveAndFlush(first);
        entityManager.clear();

        Sprint saved = sprintRepository.findById(sprint.getId()).orElseThrow();
        Map<Integer, BurndownScope> scope = scopeRepository.findAllBySprintId(sprint.getId()).stream()
                .collect(Collectors.toMap(BurndownScope::getIssueId, item -> item));
        List<BurndownPoint> points = pointRepository.findAllBySprintIdOrderByTimestampAscIdAsc(sprint.getId());
        assertTrue(saved.getActive());
        assertEquals(2, scope.size());
        assertEquals(3, scope.get(first.getId()).getEstimation());
        assertEquals(5, scope.get(second.getId()).getEstimation());
        assertFalse(scope.get(first.getId()).isDoneAtStart());
        assertFalse(scope.get(second.getId()).isDoneAtStart());
        assertEquals(1, points.size());
        assertEquals(8L, points.get(0).getRemaining());
        assertEquals(saved.getBurndownStartedAt().toInstant(), points.get(0).getTimestamp().toInstant());
        assertFalse(points.get(0).getTimestamp().toInstant().isBefore(before.toInstant().minusNanos(1000)));
        assertFalse(points.get(0).getTimestamp().toInstant().isAfter(after.toInstant().plusNanos(1000)));
        assertNotEquals(planned.toInstant(), points.get(0).getTimestamp().toInstant());
    }

    @Test
    void nullEstimationIsFrozenAsZeroAndCreatesZeroPoint() {
        Issue issue = addIssue(null, false);
        sprintService.startSprint(sprint.getId());
        entityManager.flush();
        entityManager.clear();
        List<BurndownScope> scope = scopeRepository.findAllBySprintId(sprint.getId());
        assertEquals(1, scope.size());
        assertEquals(issue.getId(), scope.get(0).getIssueId());
        assertEquals(0, scope.get(0).getEstimation());
        assertFalse(scope.get(0).isDoneAtStart());
        List<BurndownPoint> points = pointRepository.findAllBySprintIdOrderByTimestampAscIdAsc(sprint.getId());
        assertEquals(1, points.size());
        assertEquals(0L, points.get(0).getRemaining());
    }

    @Test
    void completedIssuesProduceSecondPointAtSameTime() {
        Issue done = addIssue(5, true);
        Issue todo = addIssue(3, false);
        Issue doneWithoutEstimation = addIssue(null, true);
        sprintService.startSprint(sprint.getId());
        entityManager.flush();
        entityManager.clear();
        Map<Integer, BurndownScope> scope = scopeRepository.findAllBySprintId(sprint.getId()).stream()
                .collect(Collectors.toMap(BurndownScope::getIssueId, item -> item));
        assertEquals(3, scope.size());
        assertTrue(scope.get(done.getId()).isDoneAtStart());
        assertFalse(scope.get(todo.getId()).isDoneAtStart());
        assertTrue(scope.get(doneWithoutEstimation.getId()).isDoneAtStart());
        assertEquals(0, scope.get(doneWithoutEstimation.getId()).getEstimation());
        List<BurndownPoint> points = pointRepository.findAllBySprintIdOrderByTimestampAscIdAsc(sprint.getId());
        assertEquals(2, points.size());
        assertEquals(8L, points.get(0).getRemaining());
        assertEquals(3L, points.get(1).getRemaining());
        assertEquals(points.get(0).getTimestamp().toInstant(), points.get(1).getTimestamp().toInstant());
        assertTrue(points.get(0).getId() < points.get(1).getId());
    }

    @Test
    void completedIssueWithNullEstimationStillProducesSecondPoint() {
        addIssue(null, true);
        sprintService.startSprint(sprint.getId());
        entityManager.flush();
        entityManager.clear();
        List<BurndownPoint> points = pointRepository.findAllBySprintIdOrderByTimestampAscIdAsc(sprint.getId());
        assertEquals(2, points.size());
        assertEquals(0L, points.get(0).getRemaining());
        assertEquals(0L, points.get(1).getRemaining());
        assertEquals(points.get(0).getTimestamp().toInstant(), points.get(1).getTimestamp().toInstant());
    }

    @Test
    void negativeEstimationRejectsStartWithoutWritingHistory() {
        addIssue(4, false);
        addIssue(-1, false);
        entityManager.flush();
        assertThrows(IllegalArgumentException.class, () -> sprintService.startSprint(sprint.getId()));
        entityManager.clear();
        Sprint saved = sprintRepository.findById(sprint.getId()).orElseThrow();
        assertFalse(saved.getActive());
        assertNull(saved.getBurndownStartedAt());
        assertTrue(scopeRepository.findAllBySprintId(sprint.getId()).isEmpty());
        assertTrue(pointRepository.findAllBySprintIdOrderByTimestampAscIdAsc(sprint.getId()).isEmpty());
    }
}