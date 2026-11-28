package io.github.student.agile.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.domain.BurndownPoint;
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
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = TestConfiguration.class)
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@AutoConfigureMockMvc
@Transactional
class BurndownIntegrationTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private ProjectRepository projectRepository;
    @Autowired private SprintRepository sprintRepository;
    @Autowired private IssueRepository issueRepository;
    @Autowired private IssueStatusRepository statusRepository;
    @Autowired private BurndownPointRepository pointRepository;
    @Autowired private BurndownScopeRepository scopeRepository;
    @Autowired private SprintService sprintService;
    @Autowired private EntityManager entityManager;
    @MockBean private UserService userService;

    private Project project;
    private Sprint sprint;

    @BeforeEach
    void setUp() {
        project = projectRepository.save(createProjectEntity());
        sprint = sprintRepository.save(createSprintEntity(project, false));
    }

    private String url() {
        return "/api/analytics/burndown/sprint/" + sprint.getId();
    }

    private Issue addIssue(Integer estimation, boolean done) {
        Issue issue = createIssueEntityWithSprint(sprint);
        issue.setEstimation(estimation);
        issue.setIssueStatus(statusRepository.findById((done ? DONE : TO_DO).getStatusID()).orElseThrow());
        issue = issueRepository.save(issue);
        sprint.getSprintIssues().add(issue);
        return issue;
    }

    @Test
    void missingSprintReturns404AndExistingSprintWithoutHistoryReturnsEmptyList() throws Exception {
        mvc.perform(get("/api/analytics/burndown/sprint/-1")).andExpect(status().isNotFound());
        mvc.perform(get(url())).andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId").value(sprint.getId()))
                .andExpect(jsonPath("$.unit").value("estimationPoints"))
                .andExpect(jsonPath("$.historyAvailable").value(false))
                .andExpect(jsonPath("$.points").isEmpty());
    }

    @Test
    void returnsOrderedPointsIncludingEqualTimestamps() throws Exception {
        addIssue(5, true);
        addIssue(3, false);
        sprintService.startSprint(sprint.getId());
        ZonedDateTime later = sprint.getBurndownStartedAt().plusSeconds(5).withNano(0);
        pointRepository.save(BurndownPoint.builder().sprint(sprint).timestamp(later).remaining(0L).build());
        entityManager.flush();
        entityManager.clear();

        String response = mvc.perform(get(url())).andExpect(status().isOk())
                .andExpect(jsonPath("$.historyAvailable").value(true))
                .andExpect(jsonPath("$.points.length()").value(3))
                .andExpect(jsonPath("$.points[0].remaining").value(8))
                .andExpect(jsonPath("$.points[1].remaining").value(3))
                .andExpect(jsonPath("$.points[2].remaining").value(0))
                .andReturn().getResponse().getContentAsString();
        JsonNode points = objectMapper.readTree(response).get("points");
        assertEquals(points.get(0).get("timestamp").asText(), points.get(1).get("timestamp").asText());
        assertEquals(later.toInstant(), ZonedDateTime.parse(points.get(2).get("timestamp").asText()).toInstant());
    }

    @Test
    void nullEstimationReturnsAvailableZeroPoint() throws Exception {
        addIssue(null, false);
        sprintService.startSprint(sprint.getId());
        mvc.perform(get(url())).andExpect(status().isOk())
                .andExpect(jsonPath("$.historyAvailable").value(true))
                .andExpect(jsonPath("$.points.length()").value(1))
                .andExpect(jsonPath("$.points[0].remaining").value(0));
    }

    @Test
    void stoppingSprintDeletesHistoryAndPreservesIssues() throws Exception {
        Issue issue = addIssue(4, false);
        sprintService.startSprint(sprint.getId());
        Integer sprintId = sprint.getId();
        Integer issueId = issue.getId();
        entityManager.flush();
        assertFalse(pointRepository.findAllBySprintIdOrderByTimestampAscIdAsc(sprintId).isEmpty());
        assertFalse(scopeRepository.findAllBySprintId(sprintId).isEmpty());

        sprintService.stopSprint(project.getId());
        entityManager.flush();
        entityManager.clear();

        assertFalse(sprintRepository.existsById(sprintId));
        assertTrue(pointRepository.findAllBySprintIdOrderByTimestampAscIdAsc(sprintId).isEmpty());
        assertTrue(scopeRepository.findAllBySprintId(sprintId).isEmpty());
        assertNull(issueRepository.findById(issueId).orElseThrow().getSprint());
        mvc.perform(get(url())).andExpect(status().isNotFound());
    }
}