package io.github.student.agile.issue;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.project.Project;
import io.github.student.agile.project.ProjectRepository;
import io.github.student.agile.sprint.Sprint;
import io.github.student.agile.sprint.SprintRepository;
import io.github.student.agile.sprint.SprintService;
import io.github.student.agile.user.UserService;
import jakarta.persistence.EntityManager;
import org.hibernate.envers.AuditReaderFactory;
import org.hibernate.envers.RevisionType;
import org.hibernate.envers.query.AuditEntity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

import static io.github.student.agile.builder.IssueBuilder.createDefaultIssue;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.dictionary.IssueStatusID.IN_PROGRESS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@SpringBootTest(classes = TestConfiguration.class)
class IssueAuditIntegrationTest {

    @Autowired
    private IssueService issueService;
    @Autowired
    private SprintService sprintService;
    @Autowired
    private IssueRepository issueRepository;
    @Autowired
    private ProjectRepository projectRepository;
    @Autowired
    private SprintRepository sprintRepository;
    @Autowired
    private TransactionTemplate tx;
    @Autowired
    private EntityManager entityManager;
    @MockBean
    private UserService userService;

    private Project project;

    @BeforeEach
    void setUp() {
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
        project = projectRepository.save(createProjectEntity());
    }

    @AfterEach
    void tearDown() {
        tx.executeWithoutResult(status -> {
            entityManager.createNativeQuery("DELETE FROM issue_aud").executeUpdate();
            entityManager.createNativeQuery("DELETE FROM revinfo").executeUpdate();
            entityManager.createNativeQuery("DELETE FROM backlog_issues").executeUpdate();
            issueRepository.deleteAll();
            sprintRepository.deleteAll();
            projectRepository.deleteAll();
        });
    }

    @SuppressWarnings("unchecked")
    private List<Object[]> revisionsFor(Integer issueId) {
        return tx.execute(status -> AuditReaderFactory.get(entityManager)
                .createQuery()
                .forRevisionsOfEntity(Issue.class, false, true)
                .add(AuditEntity.id().eq(issueId))
                .addOrder(AuditEntity.revisionNumber().asc())
                .getResultList());
    }

    @Test
    void createUpdateAssignSprintAndChangeStatus_createsEnversRevisions() {
        Sprint sprint = sprintRepository.save(createSprintEntity(project, Boolean.TRUE));
        Integer issueId = tx.execute(status -> issueService.createIssue(createDefaultIssue(project.getId())).getIssueID());
        tx.executeWithoutResult(status -> sprintService.addIssueToSprint(issueId, sprint.getId()));
        tx.executeWithoutResult(status -> issueService.changeIssueStatus(issueId, IN_PROGRESS.getStatusID()));

        List<Object[]> revisions = revisionsFor(issueId);

        assertEquals(3, revisions.size());
        assertEquals(RevisionType.ADD, revisions.get(0)[2]);
        assertEquals(RevisionType.MOD, revisions.get(1)[2]);
        assertEquals(sprint.getId(), ((Issue) revisions.get(1)[0]).getSprint().getId());
        assertEquals(RevisionType.MOD, revisions.get(2)[2]);
        assertEquals(IN_PROGRESS.getStatusID(), ((Issue) revisions.get(2)[0]).getIssueStatus().getId());
        assertNotNull(((AuditRevisionEntity) revisions.get(2)[1]).getChangedAt());
    }

    @Test
    void deleteIssue_createsDeleteRevisionWithStoredData() {
        Sprint sprint = sprintRepository.save(createSprintEntity(project, Boolean.TRUE));
        IssueMRO mro = createDefaultIssue(project.getId());
        Integer issueId = tx.execute(status -> issueService.createIssue(mro).getIssueID());
        tx.executeWithoutResult(status -> sprintService.addIssueToSprint(issueId, sprint.getId()));
        tx.executeWithoutResult(status -> issueService.deleteIssue(issueId));

        List<Object[]> revisions = revisionsFor(issueId);
        Object[] deleteRev = revisions.get(revisions.size() - 1);

        assertEquals(RevisionType.DEL, deleteRev[2]);
        assertEquals(mro.getEstimation(), ((Issue) deleteRev[0]).getEstimation());
    }

    @Test
    void stopSprint_stampsUncompletedIssueRevisionWithSprintClosedAt() {
        Sprint sprint = sprintRepository.save(createSprintEntity(project, Boolean.TRUE));
        Integer issueId = tx.execute(status -> issueService.createIssue(createDefaultIssue(project.getId())).getIssueID());
        tx.executeWithoutResult(status -> sprintService.addIssueToSprint(issueId, sprint.getId()));

        tx.executeWithoutResult(status -> sprintService.stopSprint(project.getId()));

        Sprint stopped = sprintRepository.findById(sprint.getId()).orElseThrow();
        List<Object[]> revisions = revisionsFor(issueId);
        Object[] lastRev = revisions.get(revisions.size() - 1);
        AuditRevisionEntity revEntity = (AuditRevisionEntity) lastRev[1];

        assertNull(((Issue) lastRev[0]).getSprint());
        assertTrue(revEntity.getChangedAt().isEqual(stopped.getClosedAt()));
    }
}