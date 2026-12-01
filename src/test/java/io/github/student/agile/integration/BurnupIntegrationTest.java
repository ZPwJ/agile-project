package io.github.student.agile.integration;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.domain.BurndownPoint;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.repository.BurndownPointRepository;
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
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.ZonedDateTime;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntityWithSprint;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.TO_DO;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = TestConfiguration.class)
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@AutoConfigureMockMvc
@Transactional
class BurnupIntegrationTest {

    @Autowired private MockMvc mvc;
    @Autowired private ProjectRepository projectRepository;
    @Autowired private SprintRepository sprintRepository;
    @Autowired private IssueRepository issueRepository;
    @Autowired private IssueStatusRepository statusRepository;
    @Autowired private BurndownPointRepository pointRepository;
    @Autowired private SprintService sprintService;
    @Autowired private EntityManager entityManager;
    @MockBean private UserService userService;

    private Sprint sprint;

    @BeforeEach
    void setUp() {
        Project project = projectRepository.save(createProjectEntity());
        sprint = sprintRepository.save(createSprintEntity(project, false));
    }

    private String url() {
        return "/api/analytics/burnup/sprint/" + sprint.getId();
    }

    private void addIssue(Integer estimation, boolean done) {
        Issue issue = createIssueEntityWithSprint(sprint);
        issue.setEstimation(estimation);
        issue.setProjectID(sprint.getProject().getId());
        issue.setIssueStatus(statusRepository.findById((done ? DONE : TO_DO).getStatusID()).orElseThrow());
        issue = issueRepository.save(issue);
        sprint.getSprintIssues().add(issue);
    }

    @Test
    void missingOrUnstartedSprintReturnsNoHistoricalPoints() throws Exception {
        mvc.perform(get("/api/analytics/burnup/sprint/-1")).andExpect(status().isNotFound());
        mvc.perform(get(url())).andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId").value(sprint.getId()))
                .andExpect(jsonPath("$.unit").value("estimationPoints"))
                .andExpect(jsonPath("$.historyAvailable").value(false))
                .andExpect(jsonPath("$.scopePolicy").value("snapshotAtSprintStart"))
                .andExpect(jsonPath("$.points").isEmpty());
    }

    @Test
    void returnsChronologicalCumulativeWorkAndFrozenSprintScopeOnly() throws Exception {
        addIssue(5, true);
        addIssue(3, false);

        Issue outsideSprint = createIssueEntityWithSprint(null);
        outsideSprint.setProjectID(sprint.getProject().getId());
        outsideSprint.setEstimation(100);
        outsideSprint.setIssueStatus(statusRepository.findById(DONE.getStatusID()).orElseThrow());
        issueRepository.save(outsideSprint);

        sprintService.startSprint(sprint.getId());
        ZonedDateTime later = sprint.getBurndownStartedAt().plusSeconds(5).withNano(0);
        pointRepository.save(BurndownPoint.builder().sprint(sprint).timestamp(later).remaining(0L).build());
        entityManager.flush();
        entityManager.clear();

        mvc.perform(get(url())).andExpect(status().isOk())
                .andExpect(jsonPath("$.historyAvailable").value(true))
                .andExpect(jsonPath("$.points.length()").value(3))
                .andExpect(jsonPath("$.points[0].completed").value(0))
                .andExpect(jsonPath("$.points[0].totalScope").value(8))
                .andExpect(jsonPath("$.points[1].completed").value(5))
                .andExpect(jsonPath("$.points[1].totalScope").value(8))
                .andExpect(jsonPath("$.points[2].completed").value(8))
                .andExpect(jsonPath("$.points[2].totalScope").value(8));

        var points = pointRepository.findAllBySprintIdOrderByTimestampAscIdAsc(sprint.getId());
        assertEquals(points.get(0).getTimestamp(), points.get(1).getTimestamp());
        assertEquals(later.toInstant(), points.get(2).getTimestamp().toInstant());
    }
}
