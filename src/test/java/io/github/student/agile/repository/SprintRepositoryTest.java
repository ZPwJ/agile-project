package io.github.student.agile.repository;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.domain.Comment;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssueStatus;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.dictionary.IssueStatusID;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.IntStream;

import static io.github.student.agile.builder.CommentBuilder.createCommentEntities;
import static io.github.student.agile.builder.IssueBuilder.createIssueEntityInSprintWithComments;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntityStartingAt;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntityWithPeriod;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.TO_DO;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        classes = TestConfiguration.class,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:sprint_repository;DB_CLOSE_DELAY=-1",
                "spring.jpa.properties.hibernate.generate_statistics=true"
        })
@Transactional
class SprintRepositoryTest {

    private static final ZonedDateTime EARLIER_START = ZonedDateTime.parse("2026-01-05T09:00:00Z");
    private static final ZonedDateTime LATER_START = ZonedDateTime.parse("2026-01-19T09:00:00Z");
    private static final ZonedDateTime NO_START_DATE = null;
    private static final ZonedDateTime NO_DATE = null;
    private static final ZonedDateTime RANGE_FROM = ZonedDateTime.parse("2026-02-01T00:00:00Z");
    private static final ZonedDateTime RANGE_TO = ZonedDateTime.parse("2026-02-28T00:00:00Z");

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private IssueRepository issueRepository;

    @Autowired
    private IssueStatusRepository issueStatusRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("given sprints with different start dates, when loading project sprints, then they are ordered from the earliest start date")
    void shouldOrderSprintsByStartDateWhenStartDatesDiffer() {
        Project project = saveProject();
        Sprint later = saveSprint(project, LATER_START);
        Sprint earlier = saveSprint(project, EARLIER_START);
        flushAndClear();

        List<Sprint> sprints = sprintRepository.findAllWithIssuesByProjectId(project.getId());

        assertThat(sprints).extracting(Sprint::getId).containsExactly(earlier.getId(), later.getId());
    }

    @Test
    @DisplayName("given sprints with the same start date, when loading project sprints, then they are ordered by id")
    void shouldOrderSprintsByIdWhenStartDatesAreEqual() {
        Project project = saveProject();
        Sprint first = saveSprint(project, EARLIER_START);
        Sprint second = saveSprint(project, EARLIER_START);
        flushAndClear();

        List<Sprint> sprints = sprintRepository.findAllWithIssuesByProjectId(project.getId());

        assertThat(sprints).extracting(Sprint::getId).containsExactly(first.getId(), second.getId());
    }

    @Test
    @DisplayName("given sprint without start date, when loading project sprints, then it is placed after sprints with start date")
    void shouldPlaceSprintLastWhenSprintHasNoStartDate() {
        Project project = saveProject();
        Sprint withoutStartDate = saveSprint(project, NO_START_DATE);
        Sprint withStartDate = saveSprint(project, LATER_START);
        flushAndClear();

        List<Sprint> sprints = sprintRepository.findAllWithIssuesByProjectId(project.getId());

        assertThat(sprints).extracting(Sprint::getId).containsExactly(withStartDate.getId(), withoutStartDate.getId());
    }

    @Test
    @DisplayName("given sprints of two projects, when loading sprints of one project, then sprints of the other project are not returned")
    void shouldReturnOnlyGivenProjectSprintsWhenAnotherProjectHasSprints() {
        Project project = saveProject();
        Project anotherProject = saveProject();
        Sprint ownSprint = saveSprint(project, EARLIER_START);
        saveIssues(saveSprint(anotherProject, EARLIER_START), 2, 1);
        flushAndClear();

        List<Sprint> sprints = sprintRepository.findAllWithIssuesByProjectId(project.getId());

        assertThat(sprints).extracting(Sprint::getId).containsExactly(ownSprint.getId());
    }

    @Test
    @DisplayName("given sprint without issues, when loading project sprints, then the sprint is returned with no issues")
    void shouldReturnSprintWithoutIssuesWhenSprintIsEmpty() {
        Project project = saveProject();
        Sprint emptySprint = saveSprint(project, EARLIER_START);
        flushAndClear();

        List<Sprint> sprints = sprintRepository.findAllWithIssuesByProjectId(project.getId());

        assertThat(sprints).extracting(Sprint::getId).containsExactly(emptySprint.getId());
        assertThat(sprints.get(0).getSprintIssues()).isEmpty();
    }

    @Test
    @DisplayName("given sprint with issues, when loading project sprints, then the sprint is returned with its issues")
    void shouldReturnSprintIssuesWhenSprintHasIssues() {
        Project project = saveProject();
        List<Issue> issues = saveIssues(saveSprint(project, EARLIER_START), 3, 0);
        flushAndClear();

        List<Sprint> sprints = sprintRepository.findAllWithIssuesByProjectId(project.getId());

        assertThat(sprints.get(0).getSprintIssues())
                .extracting(Issue::getId)
                .containsExactlyInAnyOrderElementsOf(issues.stream().map(Issue::getId).toList());
    }

    @Test
    @DisplayName("given sprints with more issues and comments, when loading project sprints with issues and comments, then the number of queries stays the same")
    void shouldExecuteSameNumberOfQueriesWhenSprintsHaveMoreIssuesAndComments() {
        Project smallProject = saveProject();
        saveIssues(saveSprint(smallProject, EARLIER_START), 1, 1);
        Project largeProject = saveProject();
        saveIssues(saveSprint(largeProject, EARLIER_START), 4, 3);
        saveIssues(saveSprint(largeProject, LATER_START), 5, 2);
        flushAndClear();

        long smallProjectQueries = countQueriesLoadingIssuesAndComments(smallProject);
        long largeProjectQueries = countQueriesLoadingIssuesAndComments(largeProject);

        assertThat(largeProjectQueries).isEqualTo(smallProjectQueries);
    }

    @Test
    @DisplayName("given sprint ended before from date, when loading project sprints in the range, then the sprint is not returned")
    void shouldNotReturnSprintWhenItEndedBeforeFrom() {
        Project project = saveProject();
        saveSprintWithPeriod(project, EARLIER_START, EARLIER_START, RANGE_FROM.minusSeconds(1));
        flushAndClear();

        List<Sprint> sprints = sprintRepository.findAllWithIssuesByProjectIdOverlapping(project.getId(), RANGE_FROM, RANGE_TO);

        assertThat(sprints).isEmpty();
    }

    @Test
    @DisplayName("given sprint started after to date, when loading project sprints in the range, then the sprint is not returned")
    void shouldNotReturnSprintWhenItStartedAfterTo() {
        Project project = saveProject();
        saveSprintWithPeriod(project, RANGE_TO.plusSeconds(1), RANGE_TO.plusSeconds(1), NO_DATE);
        flushAndClear();

        List<Sprint> sprints = sprintRepository.findAllWithIssuesByProjectIdOverlapping(project.getId(), RANGE_FROM, RANGE_TO);

        assertThat(sprints).isEmpty();
    }

    @Test
    @DisplayName("given sprint ended exactly at from date, when loading project sprints in the range, then the sprint is returned")
    void shouldReturnSprintWhenItEndedExactlyAtFrom() {
        Project project = saveProject();
        Sprint sprint = saveSprintWithPeriod(project, EARLIER_START, EARLIER_START, RANGE_FROM);
        flushAndClear();

        List<Sprint> sprints = sprintRepository.findAllWithIssuesByProjectIdOverlapping(project.getId(), RANGE_FROM, RANGE_TO);

        assertThat(sprints).extracting(Sprint::getId).containsExactly(sprint.getId());
    }

    @Test
    @DisplayName("given sprint starting exactly at to date, when loading project sprints in the range, then the sprint is returned")
    void shouldReturnSprintWhenItStartsExactlyAtTo() {
        Project project = saveProject();
        Sprint sprint = saveSprintWithPeriod(project, RANGE_TO, NO_DATE, NO_DATE);
        flushAndClear();

        List<Sprint> sprints = sprintRepository.findAllWithIssuesByProjectIdOverlapping(project.getId(), RANGE_FROM, RANGE_TO);

        assertThat(sprints).extracting(Sprint::getId).containsExactly(sprint.getId());
    }

    @Test
    @DisplayName("given sprint started before the range and not ended, when loading project sprints in the range, then the sprint is returned")
    void shouldReturnOpenEndedSprintWhenItStartedBeforeRange() {
        Project project = saveProject();
        Sprint sprint = saveSprintWithPeriod(project, EARLIER_START, EARLIER_START, NO_DATE);
        flushAndClear();

        List<Sprint> sprints = sprintRepository.findAllWithIssuesByProjectIdOverlapping(project.getId(), RANGE_FROM, RANGE_TO);

        assertThat(sprints).extracting(Sprint::getId).containsExactly(sprint.getId());
    }

    @Test
    @DisplayName("given sprint planned inside the range but actually started after to date, when loading project sprints in the range, then the sprint is not returned")
    void shouldNotReturnSprintWhenPlannedStartIsInsideRangeButActualStartIsAfterTo() {
        Project project = saveProject();
        saveSprintWithPeriod(project, RANGE_FROM.plusDays(1), RANGE_TO.plusDays(1), NO_DATE);
        flushAndClear();

        List<Sprint> sprints = sprintRepository.findAllWithIssuesByProjectIdOverlapping(project.getId(), RANGE_FROM, RANGE_TO);

        assertThat(sprints).isEmpty();
    }

    @Test
    @DisplayName("given sprint not started yet with planned start inside the range, when loading project sprints in the range, then the sprint is returned")
    void shouldReturnSprintWhenItIsNotStartedAndPlannedStartIsInsideRange() {
        Project project = saveProject();
        Sprint sprint = saveSprintWithPeriod(project, RANGE_FROM.plusDays(1), NO_DATE, NO_DATE);
        flushAndClear();

        List<Sprint> sprints = sprintRepository.findAllWithIssuesByProjectIdOverlapping(project.getId(), RANGE_FROM, RANGE_TO);

        assertThat(sprints).extracting(Sprint::getId).containsExactly(sprint.getId());
    }

    @Test
    @DisplayName("given sprints ended long ago and starting after to date, when loading project sprints with only to date, then only the sprint started before to is returned")
    void shouldReturnSprintsStartedUpToToWhenOnlyToIsGiven() {
        Project project = saveProject();
        Sprint endedLongAgo = saveSprintWithPeriod(project, EARLIER_START, EARLIER_START, LATER_START);
        saveSprintWithPeriod(project, RANGE_TO.plusDays(1), NO_DATE, NO_DATE);
        flushAndClear();

        List<Sprint> sprints = sprintRepository.findAllWithIssuesByProjectIdOverlapping(project.getId(), NO_DATE, RANGE_TO);

        assertThat(sprints).extracting(Sprint::getId).containsExactly(endedLongAgo.getId());
    }

    @Test
    @DisplayName("given sprints ended before from date and planned far after it, when loading project sprints with only from date, then only the sprint not ended before from is returned")
    void shouldReturnSprintsNotEndedBeforeFromWhenOnlyFromIsGiven() {
        Project project = saveProject();
        saveSprintWithPeriod(project, EARLIER_START, EARLIER_START, LATER_START);
        Sprint plannedLater = saveSprintWithPeriod(project, RANGE_TO.plusDays(30), NO_DATE, NO_DATE);
        flushAndClear();

        List<Sprint> sprints = sprintRepository.findAllWithIssuesByProjectIdOverlapping(project.getId(), RANGE_FROM, NO_DATE);

        assertThat(sprints).extracting(Sprint::getId).containsExactly(plannedLater.getId());
    }

    @Test
    @DisplayName("given sprint without any dates, when loading project sprints with only from date, then the sprint is not returned")
    void shouldNotReturnSprintWithoutDatesWhenOnlyFromIsGiven() {
        Project project = saveProject();
        saveSprintWithPeriod(project, NO_DATE, NO_DATE, NO_DATE);
        flushAndClear();

        List<Sprint> sprints = sprintRepository.findAllWithIssuesByProjectIdOverlapping(project.getId(), RANGE_FROM, NO_DATE);

        assertThat(sprints).isEmpty();
    }

    @Test
    @DisplayName("given sprint without any dates, when loading project sprints with only to date, then the sprint is not returned")
    void shouldNotReturnSprintWithoutDatesWhenOnlyToIsGiven() {
        Project project = saveProject();
        saveSprintWithPeriod(project, NO_DATE, NO_DATE, NO_DATE);
        flushAndClear();

        List<Sprint> sprints = sprintRepository.findAllWithIssuesByProjectIdOverlapping(project.getId(), NO_DATE, RANGE_TO);

        assertThat(sprints).isEmpty();
    }

    @Test
    @DisplayName("given sprint without any dates, when loading project sprints without range, then the sprint is returned")
    void shouldReturnSprintWithoutDatesWhenNoRangeIsGiven() {
        Project project = saveProject();
        Sprint sprint = saveSprintWithPeriod(project, NO_DATE, NO_DATE, NO_DATE);
        flushAndClear();

        List<Sprint> sprints = sprintRepository.findAllWithIssuesByProjectIdOverlapping(project.getId(), NO_DATE, NO_DATE);

        assertThat(sprints).extracting(Sprint::getId).containsExactly(sprint.getId());
    }

    @Test
    @DisplayName("given sprints of two projects inside the range, when loading sprints of one project in the range, then sprints of the other project are not returned")
    void shouldReturnOnlyGivenProjectSprintsWhenFilteringByRange() {
        Project project = saveProject();
        Project anotherProject = saveProject();
        Sprint ownSprint = saveSprintWithPeriod(project, RANGE_FROM.plusDays(1), NO_DATE, NO_DATE);
        saveSprintWithPeriod(anotherProject, RANGE_FROM.plusDays(1), NO_DATE, NO_DATE);
        flushAndClear();

        List<Sprint> sprints = sprintRepository.findAllWithIssuesByProjectIdOverlapping(project.getId(), RANGE_FROM, RANGE_TO);

        assertThat(sprints).extracting(Sprint::getId).containsExactly(ownSprint.getId());
    }

    @Test
    @DisplayName("given sprints inside the range saved in reverse order, when loading project sprints in the range, then they are ordered from the earliest start date")
    void shouldOrderSprintsByStartDateWhenFilteringByRange() {
        Project project = saveProject();
        Sprint later = saveSprintWithPeriod(project, RANGE_FROM.plusDays(14), NO_DATE, NO_DATE);
        Sprint earlier = saveSprintWithPeriod(project, RANGE_FROM.plusDays(1), NO_DATE, NO_DATE);
        flushAndClear();

        List<Sprint> sprints = sprintRepository.findAllWithIssuesByProjectIdOverlapping(project.getId(), RANGE_FROM, RANGE_TO);

        assertThat(sprints).extracting(Sprint::getId).containsExactly(earlier.getId(), later.getId());
    }

    @Test
    @DisplayName("given sprint inside the range with issues, when loading project sprints in the range, then the sprint is returned with its issues")
    void shouldReturnSprintIssuesWhenFilteringByRange() {
        Project project = saveProject();
        List<Issue> issues = saveIssues(saveSprintWithPeriod(project, RANGE_FROM.plusDays(1), NO_DATE, NO_DATE), 3, 0);
        flushAndClear();

        List<Sprint> sprints = sprintRepository.findAllWithIssuesByProjectIdOverlapping(project.getId(), RANGE_FROM, RANGE_TO);

        assertThat(sprints.get(0).getSprintIssues())
                .extracting(Issue::getId)
                .containsExactlyInAnyOrderElementsOf(issues.stream().map(Issue::getId).toList());
    }

    @Test
    @DisplayName("given sprints in the range with more issues and comments, when loading project sprints in the range with issues and comments, then the number of queries stays the same")
    void shouldExecuteSameNumberOfQueriesWhenFilteringByRangeAndSprintsHaveMoreIssuesAndComments() {
        Project smallProject = saveProject();
        saveIssues(saveSprintWithPeriod(smallProject, RANGE_FROM.plusDays(1), NO_DATE, NO_DATE), 1, 1);
        Project largeProject = saveProject();
        saveIssues(saveSprintWithPeriod(largeProject, RANGE_FROM.plusDays(1), NO_DATE, NO_DATE), 4, 3);
        saveIssues(saveSprintWithPeriod(largeProject, RANGE_FROM.plusDays(14), NO_DATE, NO_DATE), 5, 2);
        flushAndClear();

        long smallProjectQueries = countQueriesLoadingIssuesAndCommentsInRange(smallProject);
        long largeProjectQueries = countQueriesLoadingIssuesAndCommentsInRange(largeProject);

        assertThat(largeProjectQueries).isEqualTo(smallProjectQueries);
    }

    private Sprint saveSprintWithPeriod(Project project, ZonedDateTime startDate, ZonedDateTime startedAt, ZonedDateTime endedAt) {
        return sprintRepository.save(createSprintEntityWithPeriod(project, startDate, startedAt, endedAt));
    }

    private long countQueriesLoadingIssuesAndCommentsInRange(Project project) {
        return countQueries(() -> sprintRepository.findAllWithIssuesByProjectIdOverlapping(project.getId(), RANGE_FROM, RANGE_TO));
    }

    private Project saveProject() {
        return projectRepository.save(createProjectEntity());
    }

    private Sprint saveSprint(Project project, ZonedDateTime startDate) {
        return sprintRepository.save(createSprintEntityStartingAt(project, startDate));
    }

    private List<Issue> saveIssues(Sprint sprint, int issueCount, int commentsPerIssue) {
        return IntStream.range(0, issueCount)
                .mapToObj(index -> createIssueEntityInSprintWithComments(
                        sprint, issueStatus(index % 2 == 0 ? DONE : TO_DO), createCommentEntities(commentsPerIssue)))
                .map(issueRepository::save)
                .toList();
    }

    private IssueStatus issueStatus(IssueStatusID statusID) {
        return issueStatusRepository.findById(statusID.getStatusID()).orElseThrow();
    }

    private long countQueriesLoadingIssuesAndComments(Project project) {
        return countQueries(() -> sprintRepository.findAllWithIssuesByProjectId(project.getId()));
    }

    private long countQueries(Supplier<List<Sprint>> loadSprints) {
        entityManager.clear();
        Statistics statistics = statistics();
        statistics.clear();
        loadSprints.get().stream()
                .flatMap(sprint -> sprint.getSprintIssues().stream())
                .flatMap(issue -> issue.getComments().stream())
                .map(Comment::getBody)
                .toList();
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
