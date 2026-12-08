package io.github.student.agile.service;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.domain.IssueHistory;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.request.IssueMRO;
import io.github.student.agile.resource.repository.IssueHistoryRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.IssueHistoryService;
import io.github.student.agile.resource.service.IssueService;
import io.github.student.agile.resource.service.SprintService;
import io.github.student.agile.resource.service.UserService;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.util.List;

import static io.github.student.agile.builder.IssueBuilder.createDefaultIssue;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.IN_PROGRESS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@SpringBootTest(classes = TestConfiguration.class)
@Transactional
public class IssueHistoryServiceTest {

    @Autowired
    private IssueService issueService;

    @Autowired
    private SprintService sprintService;

    @Autowired
    private IssueHistoryService issueHistoryService;

    @Autowired
    private IssueHistoryRepository issueHistoryRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @MockBean
    private UserService userService;

    private Project project;

    @BeforeEach
    void setUp() {
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
        project = projectRepository.save(createProjectEntity());
    }

    @Test
    public void createIssue_recordsInitialHistorySnapshotTest() {

        //given
        IssueMRO issueMRO = createDefaultIssue(project.getId());

        //when
        var created = issueService.createIssue(issueMRO);
        List<IssueHistory> history = issueHistoryRepository.findAllByIssueIdOrderByChangedAtAsc(created.getIssueID());

        //then
        assertEquals(1, history.size());
        IssueHistory entry = history.get(0);
        assertEquals(created.getIssueID(), entry.getIssueId());
        assertEquals(issueMRO.getEstimation(), entry.getEstimation());
        assertNull(entry.getSprintId());
        assertNotNull(entry.getChangedAt());
    }

    @Test
    public void addAndDeleteIssueFromSprint_recordsHistorySnapshotsTest() {

        //given
        Sprint sprint = sprintRepository.save(createSprintEntity(project, Boolean.FALSE));
        var created = issueService.createIssue(createDefaultIssue(project.getId()));

        //when
        sprintService.addIssueToSprint(created.getIssueID(), sprint.getId());
        sprintService.deleteIssueFromSprint(sprint.getId(), created.getIssueID());

        List<IssueHistory> sprintHistory = issueHistoryService.getSprintHistory(sprint.getId());
        List<IssueHistory> issueHistory = issueHistoryRepository.findAllByIssueIdOrderByChangedAtAsc(created.getIssueID());

        //then
        assertEquals(3, issueHistory.size()); // create, add to sprint, delete from sprint
        assertEquals(1, sprintHistory.size()); // only the entry with sprint_id
        assertEquals(sprint.getId(), sprintHistory.get(0).getSprintId());
        assertNull(issueHistory.get(2).getSprintId());
    }

    @Test
    public void deleteIssueInSprint_recordsSnapshotWithoutSprintTest() {

        //given
        Sprint sprint = sprintRepository.save(createSprintEntity(project, Boolean.TRUE));
        var created = issueService.createIssue(createDefaultIssue(project.getId()));
        sprintService.addIssueToSprint(created.getIssueID(), sprint.getId());

        //when
        issueService.deleteIssue(created.getIssueID());
        List<IssueHistory> issueHistory = issueHistoryRepository.findAllByIssueIdOrderByChangedAtAsc(created.getIssueID());

        //then
        assertEquals(3, issueHistory.size()); // create, add to sprint, delete
        assertNull(issueHistory.get(2).getSprintId());
        assertEquals(created.getIssueID(), issueHistory.get(2).getIssueId());
    }

    @Test
    public void deleteIssueOutsideSprint_recordsNoExtraSnapshotTest() {

        //given
        var created = issueService.createIssue(createDefaultIssue(project.getId()));

        //when
        issueService.deleteIssue(created.getIssueID());
        List<IssueHistory> issueHistory = issueHistoryRepository.findAllByIssueIdOrderByChangedAtAsc(created.getIssueID());

        //then
        assertEquals(1, issueHistory.size()); // only the creation snapshot
    }

    @Test
    public void changeIssueStatus_recordsHistorySnapshotTest() {

        //given
        Sprint sprint = sprintRepository.save(createSprintEntity(project, Boolean.TRUE));
        var created = issueService.createIssue(createDefaultIssue(project.getId()));
        sprintService.addIssueToSprint(created.getIssueID(), sprint.getId());

        //when
        issueService.changeIssueStatus(created.getIssueID(), IN_PROGRESS.getStatusID());
        List<IssueHistory> issueHistory = issueHistoryRepository.findAllByIssueIdOrderByChangedAtAsc(created.getIssueID());

        //then
        assertEquals(3, issueHistory.size());
        assertEquals(IN_PROGRESS.getStatusID(), issueHistory.get(2).getStatusId());
        assertEquals(sprint.getId(), issueHistory.get(2).getSprintId());
    }

    @Test
    public void findAllForIssuesEverInSprint_returnsWholeHistoryOfSprintIssuesOnlyTest() {

        //given
        Sprint sprint = sprintRepository.save(createSprintEntity(project, Boolean.FALSE));
        var inSprint = issueService.createIssue(createDefaultIssue(project.getId()));
        var neverInSprint = issueService.createIssue(createDefaultIssue(project.getId()));
        sprintService.addIssueToSprint(inSprint.getIssueID(), sprint.getId());
        sprintService.deleteIssueFromSprint(sprint.getId(), inSprint.getIssueID());

        //when
        List<IssueHistory> history = issueHistoryRepository.findAllForIssuesEverInSprint(sprint.getId());

        //then
        assertEquals(3, history.size()); // create, add to sprint, delete from sprint
        assertTrue(history.stream().allMatch(h -> h.getIssueId().equals(inSprint.getIssueID())));
        assertTrue(history.stream().noneMatch(h -> h.getIssueId().equals(neverInSprint.getIssueID())));
        assertNull(history.get(0).getSprintId());
        assertEquals(sprint.getId(), history.get(1).getSprintId());
        assertNull(history.get(2).getSprintId());
    }

    @Test
    public void stopSprint_stampsCloseSnapshotWithSprintClosedAtTest() {

        //given
        Sprint sprint = sprintRepository.save(createSprintEntity(project, Boolean.TRUE));
        var created = issueService.createIssue(createDefaultIssue(project.getId()));
        sprintService.addIssueToSprint(created.getIssueID(), sprint.getId());

        //when
        sprintService.stopSprint(project.getId());
        List<IssueHistory> issueHistory = issueHistoryRepository.findAllByIssueIdOrderByChangedAtAsc(created.getIssueID());
        IssueHistory closeSnapshot = issueHistory.get(issueHistory.size() - 1);

        //then
        assertNull(closeSnapshot.getSprintId());
        assertTrue(closeSnapshot.getChangedAt().isEqual(sprint.getClosedAt()));
        assertTrue(sprint.getEndDate().isEqual(sprint.getClosedAt()));
    }
}