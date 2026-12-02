package io.github.student.agile.repository;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.analytics.SprintIssueState;
import io.github.student.agile.resource.analytics.SprintIssueStateRow;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.UserService;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.util.List;

import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_PROGRESS;
import static java.lang.Boolean.FALSE;
import static java.lang.Boolean.TRUE;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = TestConfiguration.class)
@Transactional
class IssueRepositoryTest {

    @Autowired
    private IssueRepository issueRepository;

    @Autowired
    private IssueStatusRepository issueStatusRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private EntityManager entityManager;

    @MockBean
    private UserService userService;

    private Sprint sprint;
    private Sprint otherSprint;

    @BeforeEach
    void setUp() {
        Project project = projectRepository.save(createProjectEntity());
        sprint = sprintRepository.save(createSprintEntity(project, TRUE));

        Sprint other = createSprintEntity(project, FALSE);
        other.setName("Other sprint");
        otherSprint = sprintRepository.save(other);
    }

    @Test
    void findStatesBySprintId_returnsStatusAndEstimationOfIssuesOfGivenSprintOnly() {
        // given
        issueRepository.save(issue(sprint, DONE.getStatusID(), 3));
        issueRepository.save(issue(sprint, IN_PROGRESS.getStatusID(), null));
        issueRepository.save(issue(sprint, null, 5));
        issueRepository.save(issue(otherSprint, DONE.getStatusID(), 8));
        entityManager.flush();
        entityManager.clear();

        // when
        List<SprintIssueState> result = issueRepository.findStatesBySprintId(sprint.getId());

        // then: an issue without a status is not dropped by the join
        assertThat(result).containsExactlyInAnyOrder(
                new SprintIssueState(DONE.getStatusID(), 3),
                new SprintIssueState(IN_PROGRESS.getStatusID(), null),
                new SprintIssueState(null, 5));
    }

    @Test
    void findStatesBySprintId_sprintWithoutIssues_returnsEmptyList() {
        assertThat(issueRepository.findStatesBySprintId(sprint.getId())).isEmpty();
    }

    @Test
    void findStatesBySprintIdIn_returnsStatesWithSprintIdOfGivenSprintsOnly() {
        // given
        Sprint notRequested = createSprintEntity(sprint.getProject(), FALSE);
        notRequested.setName("Not requested sprint");
        notRequested = sprintRepository.save(notRequested);

        issueRepository.save(issue(sprint, DONE.getStatusID(), 3));
        issueRepository.save(issue(sprint, null, null));
        issueRepository.save(issue(otherSprint, IN_PROGRESS.getStatusID(), 5));
        issueRepository.save(issue(notRequested, DONE.getStatusID(), 8));
        issueRepository.save(issue(null, DONE.getStatusID(), 13));
        entityManager.flush();
        entityManager.clear();

        // when
        List<SprintIssueStateRow> result = issueRepository.findStatesBySprintIdIn(
                List.of(sprint.getId(), otherSprint.getId()));

        // then: an issue without a status or estimation is not dropped by the join
        assertThat(result).containsExactlyInAnyOrder(
                new SprintIssueStateRow(sprint.getId(), DONE.getStatusID(), 3),
                new SprintIssueStateRow(sprint.getId(), null, null),
                new SprintIssueStateRow(otherSprint.getId(), IN_PROGRESS.getStatusID(), 5));
    }

    private Issue issue(Sprint issueSprint, Integer statusId, Integer estimation) {
        return Issue.builder()
                .name("Issue")
                .estimation(estimation)
                .sprint(issueSprint)
                .issueStatus(statusId == null ? null : issueStatusRepository.getReferenceById(statusId))
                .build();
    }
}
