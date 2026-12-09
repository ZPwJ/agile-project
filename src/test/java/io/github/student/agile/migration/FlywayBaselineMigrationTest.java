package io.github.student.agile.migration;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.IssuePriority;
import io.github.student.agile.resource.domain.IssueStatus;
import io.github.student.agile.resource.domain.IssueType;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueEvent;
import io.github.student.agile.resource.domain.dictionary.IssuePriorityEnum;
import io.github.student.agile.resource.domain.dictionary.IssueStatusEnum;
import io.github.student.agile.resource.domain.dictionary.IssueTypeEnum;
import io.github.student.agile.resource.repository.IssuePriorityRepository;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.IssueTypeRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintIssueEventRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithIssueStatus;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintIssueEventBuilder.EVENT_ESTIMATION;
import static io.github.student.agile.builder.SprintIssueEventBuilder.EVENT_OCCURRED_AT;
import static io.github.student.agile.builder.SprintIssueEventBuilder.createSprintIssueEvent;
import static io.github.student.agile.builder.SprintBuilder.SPRINT_ENDED_AT;
import static io.github.student.agile.builder.SprintBuilder.SPRINT_STARTED_AT;
import static io.github.student.agile.builder.SprintBuilder.createFinishedSprintEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.SprintIssueEventType.COMPLETED;
import static java.lang.Boolean.FALSE;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        classes = TestConfiguration.class,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:flyway_baseline;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
                "spring.flyway.enabled=true",
                "spring.jpa.hibernate.ddl-auto=none",
                "spring.jpa.defer-datasource-initialization=false",
                "spring.sql.init.mode=never"
        })
@Transactional
class FlywayBaselineMigrationTest {

    private static final int DEMO_PROJECT_ID = 900001;

    @Autowired
    private IssueStatusRepository issueStatusRepository;

    @Autowired
    private IssueTypeRepository issueTypeRepository;

    @Autowired
    private IssuePriorityRepository issuePriorityRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private IssueRepository issueRepository;

    @Autowired
    private SprintIssueEventRepository sprintIssueEventRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("given baseline migration applied, when reading issue statuses, then every workflow status is available")
    void shouldProvideAllIssueStatusesWhenBaselineMigrationIsApplied() {
        List<IssueStatusEnum> statuses = issueStatusRepository.findAll().stream()
                .map(IssueStatus::getStatusName)
                .toList();

        assertThat(statuses).containsExactlyInAnyOrder(IssueStatusEnum.values());
    }

    @Test
    @DisplayName("given baseline migration applied, when reading issue types, then every issue type is available")
    void shouldProvideAllIssueTypesWhenBaselineMigrationIsApplied() {
        List<IssueTypeEnum> types = issueTypeRepository.findAll().stream()
                .map(IssueType::getType)
                .toList();

        assertThat(types).containsExactlyInAnyOrder(IssueTypeEnum.values());
    }

    @Test
    @DisplayName("given baseline migration applied, when reading issue priorities, then every priority is available")
    void shouldProvideAllIssuePrioritiesWhenBaselineMigrationIsApplied() {
        List<IssuePriorityEnum> priorities = issuePriorityRepository.findAll().stream()
                .map(IssuePriority::getPriority)
                .toList();

        assertThat(priorities).containsExactlyInAnyOrder(IssuePriorityEnum.values());
    }

    @Test
    @DisplayName("given baseline migration applied, when reading the DONE status by its id, then the id matches the code constant")
    void shouldMapDoneStatusIdToDoneNameWhenBaselineMigrationIsApplied() {
        IssueStatus done = issueStatusRepository.findById(DONE.getStatusID()).orElseThrow();

        assertThat(done.getStatusName()).isEqualTo(IssueStatusEnum.DONE);
    }

    @Test
    @DisplayName("given migrations applied without the demo profile, when reading projects, then no demo project is loaded")
    void shouldNotLoadDemoDataWhenDemoProfileIsInactive() {
        boolean isDemoProjectLoaded = projectRepository.existsById(DEMO_PROJECT_ID);

        assertThat(isDemoProjectLoaded).isFalse();
    }

    @Test
    @DisplayName("given schema created by migrations, when an issue assigned to a sprint is saved, then it is read back with its sprint")
    void shouldReadBackIssueWithSprintWhenSchemaIsCreatedByMigrations() {
        IssueStatus doneStatus = issueStatusRepository.findById(DONE.getStatusID()).orElseThrow();
        Project project = projectRepository.save(createProjectEntity());
        Sprint sprint = sprintRepository.save(createSprintEntity(project, FALSE));
        Issue issue = createIssueEntityWithIssueStatus(doneStatus);
        issue.setSprint(sprint);
        issue.setProjectID(project.getId());

        Integer issueId = issueRepository.saveAndFlush(issue).getId();
        entityManager.clear();

        Issue persisted = issueRepository.findById(issueId).orElseThrow();
        assertThat(persisted.getSprint().getId()).isEqualTo(sprint.getId());
    }

    @Test
    @DisplayName("given schema created by migrations, when a finished sprint is saved, then its actual start and end are read back")
    void shouldReadBackActualStartAndEndWhenFinishedSprintIsSaved() {
        Project project = projectRepository.save(createProjectEntity());
        Integer sprintId = sprintRepository.saveAndFlush(createFinishedSprintEntity(project)).getId();
        entityManager.clear();

        Sprint persisted = sprintRepository.findById(sprintId).orElseThrow();

        assertThat(persisted.isFinished()).isTrue();
        assertThat(persisted.getStartedAt().toInstant()).isEqualTo(SPRINT_STARTED_AT.toInstant());
        assertThat(persisted.getEndedAt().toInstant()).isEqualTo(SPRINT_ENDED_AT.toInstant());
    }

    @Test
    @DisplayName("given schema created by migrations, when an event refers to a sprint and an issue that do not exist, then it is saved and read back")
    void shouldReadBackEventWithoutExistingSprintAndIssueWhenSchemaIsCreatedByMigrations() {
        Integer missingSprintId = -1;
        Integer missingIssueId = -2;
        Integer eventId = sprintIssueEventRepository.saveAndFlush(createSprintIssueEvent(missingSprintId, missingIssueId, COMPLETED)).getId();
        entityManager.clear();

        SprintIssueEvent persisted = sprintIssueEventRepository.findById(eventId).orElseThrow();

        assertThat(persisted.getSprintId()).isEqualTo(missingSprintId);
        assertThat(persisted.getIssueId()).isEqualTo(missingIssueId);
        assertThat(persisted.getType()).isEqualTo(COMPLETED);
        assertThat(persisted.getEstimation()).isEqualTo(EVENT_ESTIMATION);
        assertThat(persisted.getOccurredAt().toInstant()).isEqualTo(EVENT_OCCURRED_AT.toInstant());
    }
}
