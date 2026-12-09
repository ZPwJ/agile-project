package io.github.student.agile.repository;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.SprintSummaryService;
import io.github.student.agile.resource.service.UserService;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.stream.IntStream;

import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createFinishedSprintEntity;
import static io.github.student.agile.builder.SprintIssueEventBuilder.createSprintIssueEvent;
import static io.github.student.agile.builder.SprintIssueEventBuilder.createSprintIssueEventAt;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMPLETED;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.SCOPE_AT_START;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@SpringBootTest(
        classes = TestConfiguration.class,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:sprint_issue_event_repository;DB_CLOSE_DELAY=-1",
                "spring.jpa.properties.hibernate.generate_statistics=true"
        })
@Transactional
class SprintIssueEventRepositoryTest {

    private static final Integer FIRST_SPRINT_ID = 1001;
    private static final Integer SECOND_SPRINT_ID = 1002;
    private static final Integer OTHER_SPRINT_ID = 1003;
    private static final Integer FIRST_ISSUE_ID = 101;
    private static final Integer SECOND_ISSUE_ID = 102;
    private static final ZonedDateTime EARLIER = ZonedDateTime.parse("2026-01-02T09:00:00Z");
    private static final ZonedDateTime LATER = ZonedDateTime.parse("2026-01-03T09:00:00Z");

    @Autowired
    private SprintIssueEventRepository sprintIssueEventRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private SprintSummaryService sprintSummaryService;

    @Autowired
    private EntityManager entityManager;

    @MockBean
    private UserService userService;

    @BeforeEach
    void setUp() {
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
    }

    @Test
    @DisplayName("given events of several sprints, when loading events of chosen sprints, then events of other sprints are not returned")
    void shouldReturnOnlyEventsOfRequestedSprintsWhenOtherSprintsHaveEvents() {
        sprintIssueEventRepository.saveAll(List.of(
                createSprintIssueEvent(FIRST_SPRINT_ID, FIRST_ISSUE_ID, SCOPE_AT_START),
                createSprintIssueEvent(SECOND_SPRINT_ID, SECOND_ISSUE_ID, SCOPE_AT_START),
                createSprintIssueEvent(OTHER_SPRINT_ID, FIRST_ISSUE_ID, SCOPE_AT_START)));
        flushAndClear();

        List<SprintIssueEvent> events = sprintIssueEventRepository
                .findAllBySprintIdInOrderByOccurredAtAscIdAsc(List.of(FIRST_SPRINT_ID, SECOND_SPRINT_ID));

        assertThat(events).extracting(SprintIssueEvent::getSprintId)
                .containsExactlyInAnyOrder(FIRST_SPRINT_ID, SECOND_SPRINT_ID);
    }

    @Test
    @DisplayName("given events of several sprints saved out of order, when loading events of those sprints, then they are ordered by occurrence time and id")
    void shouldOrderEventsByOccurredAtAndIdWhenEventsComeFromManySprints() {
        List<SprintIssueEvent> saved = sprintIssueEventRepository.saveAll(List.of(
                createSprintIssueEventAt(FIRST_SPRINT_ID, FIRST_ISSUE_ID, COMPLETED, LATER),
                createSprintIssueEventAt(SECOND_SPRINT_ID, SECOND_ISSUE_ID, SCOPE_AT_START, EARLIER),
                createSprintIssueEventAt(FIRST_SPRINT_ID, FIRST_ISSUE_ID, SCOPE_AT_START, EARLIER),
                createSprintIssueEventAt(SECOND_SPRINT_ID, SECOND_ISSUE_ID, ADDED, LATER)));
        flushAndClear();

        List<SprintIssueEvent> events = sprintIssueEventRepository
                .findAllBySprintIdInOrderByOccurredAtAscIdAsc(List.of(FIRST_SPRINT_ID, SECOND_SPRINT_ID));

        assertThat(events).extracting(SprintIssueEvent::getId).containsExactly(
                saved.get(1).getId(), saved.get(2).getId(), saved.get(0).getId(), saved.get(3).getId());
    }

    @Test
    @DisplayName("given projects with one and with many finished sprints, when getting sprints summary, then the number of queries stays the same")
    void shouldExecuteSameNumberOfQueriesWhenProjectHasMoreFinishedSprints() {
        Project smallProject = saveProjectWithFinishedSprints(1);
        Project largeProject = saveProjectWithFinishedSprints(3);
        flushAndClear();

        long smallProjectQueries = countQueriesOfSprintsSummary(smallProject);
        long largeProjectQueries = countQueriesOfSprintsSummary(largeProject);

        assertThat(largeProjectQueries).isEqualTo(smallProjectQueries);
    }

    private Project saveProjectWithFinishedSprints(int sprintCount) {
        Project project = projectRepository.save(createProjectEntity());
        IntStream.range(0, sprintCount)
                .mapToObj(index -> sprintRepository.save(createFinishedSprintEntity(project)))
                .forEach(sprint -> sprintIssueEventRepository.saveAll(List.of(
                        createSprintIssueEvent(sprint.getId(), FIRST_ISSUE_ID, SCOPE_AT_START),
                        createSprintIssueEvent(sprint.getId(), FIRST_ISSUE_ID, COMPLETED))));
        return project;
    }

    private long countQueriesOfSprintsSummary(Project project) {
        entityManager.clear();
        Statistics statistics = statistics();
        statistics.clear();
        sprintSummaryService.getProjectSprintsSummary(project.getId());
        return statistics.getPrepareStatementCount();
    }

    private Statistics statistics() {
        return entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
