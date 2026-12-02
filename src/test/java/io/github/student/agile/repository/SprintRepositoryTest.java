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
import java.util.stream.IntStream;

import static io.github.student.agile.builder.CommentBuilder.createCommentEntities;
import static io.github.student.agile.builder.IssueBuilder.createIssueEntityInSprintWithComments;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntityStartingAt;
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
        entityManager.clear();
        Statistics statistics = statistics();
        statistics.clear();
        sprintRepository.findAllWithIssuesByProjectId(project.getId()).stream()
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
