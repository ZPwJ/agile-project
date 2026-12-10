
package io.github.student.agile.analytics;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;

import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.builder.UserBuilder.prepareAnotherUserMock;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(classes = TestConfiguration.class)
@Transactional
class SprintComparisonFilteringIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private SprintRepository sprintRepository;

    @Autowired
    private EntityManager entityManager;

    @MockBean
    private UserService userService;

    private Project project;

    @BeforeEach
    void setUp() {
        when(userService.getCurrentLoggedUser())
                .thenReturn(createCurrentLoggedInUser());

        project = projectRepository.save(createProjectEntity());
    }

    @Test
    void comparison_includesOverlappingSprints() throws Exception {

        saveFinishedSprint(
                project, "Before range",
                "2026-03-01T09:00:00Z",
                "2026-03-09T15:00:00Z");

        Sprint leftOverlap = saveFinishedSprint(
                project, "Left overlap",
                "2026-03-05T09:00:00Z",
                "2026-03-12T15:00:00Z");

        Sprint inside = saveFinishedSprint(
                project, "Inside range",
                "2026-03-12T09:00:00Z",
                "2026-03-18T15:00:00Z");

        Sprint rightOverlap = saveFinishedSprint(
                project, "Right overlap",
                "2026-03-18T09:00:00Z",
                "2026-03-25T15:00:00Z");

        saveFinishedSprint(
                project, "After range",
                "2026-03-21T09:00:00Z",
                "2026-03-30T15:00:00Z");

        getComparison(project.getId(), "2026-03-10", "2026-03-20")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(project.getId()))
                .andExpect(jsonPath("$.unit").value("STORY_POINTS"))
                .andExpect(jsonPath("$.from").value("2026-03-10"))
                .andExpect(jsonPath("$.to").value("2026-03-20"))
                .andExpect(jsonPath("$.sprints", hasSize(3)))
                .andExpect(jsonPath("$.sprints[0].sprintId")
                        .value(leftOverlap.getId()))
                .andExpect(jsonPath("$.sprints[1].sprintId")
                        .value(inside.getId()))
                .andExpect(jsonPath("$.sprints[2].sprintId")
                        .value(rightOverlap.getId()));
    }

    @Test
    void comparison_includesSprintContainingEntireRange() throws Exception {

        Sprint sprint = saveFinishedSprint(
                project, "Containing range",
                "2026-03-01T09:00:00Z",
                "2026-03-31T15:00:00Z");

        getComparison(project.getId(), "2026-03-10", "2026-03-20")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprints", hasSize(1)))
                .andExpect(jsonPath("$.sprints[0].sprintId")
                        .value(sprint.getId()));
    }

    @Test
    void comparison_includesBothDateBoundaries() throws Exception {

        Sprint endsOnFrom = saveFinishedSprint(
                project, "Ends on from",
                "2026-03-01T09:00:00Z",
                "2026-03-10T00:00:00Z");

        Sprint startsOnTo = saveFinishedSprint(
                project, "Starts on to",
                "2026-03-20T23:59:59Z",
                "2026-03-25T15:00:00Z");

        getComparison(project.getId(), "2026-03-10", "2026-03-20")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprints", hasSize(2)))
                .andExpect(jsonPath("$.sprints[0].sprintId")
                        .value(endsOnFrom.getId()))
                .andExpect(jsonPath("$.sprints[1].sprintId")
                        .value(startsOnTo.getId()));
    }

    @Test
    void comparison_acceptsSingleDayRange() throws Exception {

        Sprint sprint = saveFinishedSprint(
                project, "Single day",
                "2026-03-15T09:00:00Z",
                "2026-03-15T15:00:00Z");

        getComparison(project.getId(), "2026-03-15", "2026-03-15")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprints", hasSize(1)))
                .andExpect(jsonPath("$.sprints[0].sprintId")
                        .value(sprint.getId()));
    }

    @Test
    void comparison_filtersUsingOnlyFrom() throws Exception {

        saveFinishedSprint(
                project, "Before from",
                "2026-03-01T09:00:00Z",
                "2026-03-09T15:00:00Z");

        Sprint expected = saveFinishedSprint(
                project, "After from",
                "2026-03-05T09:00:00Z",
                "2026-03-15T15:00:00Z");

        getComparison(project.getId(), "2026-03-10", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-03-10"))
                .andExpect(jsonPath("$.to").value(nullValue()))
                .andExpect(jsonPath("$.sprints", hasSize(1)))
                .andExpect(jsonPath("$.sprints[0].sprintId")
                        .value(expected.getId()));
    }

    @Test
    void comparison_filtersUsingOnlyTo() throws Exception {

        Sprint expected = saveFinishedSprint(
                project, "Before to",
                "2026-03-01T09:00:00Z",
                "2026-03-15T15:00:00Z");

        saveFinishedSprint(
                project, "After to",
                "2026-03-11T09:00:00Z",
                "2026-03-20T15:00:00Z");

        getComparison(project.getId(), null, "2026-03-10")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value(nullValue()))
                .andExpect(jsonPath("$.to").value("2026-03-10"))
                .andExpect(jsonPath("$.sprints", hasSize(1)))
                .andExpect(jsonPath("$.sprints[0].sprintId")
                        .value(expected.getId()));
    }

    @Test
    void comparison_excludesPlannedSprintsWhenFiltering() throws Exception {

        Sprint planned = saveSprint(
                project, "Planned sprint",
                "2026-03-12T09:00:00Z",
                null, false, false);

        getComparison(project.getId(), null, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprints", hasSize(1)))
                .andExpect(jsonPath("$.sprints[0].sprintId")
                        .value(planned.getId()))
                .andExpect(jsonPath("$.sprints[0].state")
                        .value("PLANNED"));

        getComparison(project.getId(), "2026-03-10", "2026-03-20")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprints", hasSize(0)));

        getComparison(project.getId(), "2026-03-10", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprints", hasSize(0)));

        getComparison(project.getId(), null, "2026-03-20")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprints", hasSize(0)));
    }

    @Test
    void comparison_usesTodayAsActiveSprintEndDate() throws Exception {

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate start = today.minusDays(10);

        Sprint active = saveSprint(
                project, "Active sprint",
                start.atStartOfDay(ZoneOffset.UTC).toString(),
                null, true, false);

        getComparison(
                project.getId(),
                today.toString(),
                today.toString())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprints", hasSize(1)))
                .andExpect(jsonPath("$.sprints[0].sprintId")
                        .value(active.getId()))
                .andExpect(jsonPath("$.sprints[0].state")
                        .value("ACTIVE"))
                .andExpect(jsonPath("$.sprints[0].endDate")
                        .value(nullValue()));

        getComparison(
                project.getId(),
                today.plusDays(1).toString(),
                null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprints", hasSize(0)));

        getComparison(
                project.getId(),
                null,
                start.minusDays(1).toString())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprints", hasSize(0)));
    }

    @Test
    void comparison_filtersDatesUsingUtc() throws Exception {

        Sprint expected = saveFinishedSprint(
                project, "UTC boundary",
                "2026-03-10T00:30:00+02:00",
                "2026-03-10T01:30:00+02:00");

        saveFinishedSprint(
                project, "Outside UTC range",
                "2026-03-09T23:30:00-02:00",
                "2026-03-10T03:00:00-02:00");

        getComparison(project.getId(), "2026-03-09", "2026-03-09")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprints", hasSize(1)))
                .andExpect(jsonPath("$.sprints[0].sprintId")
                        .value(expected.getId()));
    }

    @Test
    void comparison_doesNotIncludeOtherProjects() throws Exception {

        Sprint expected = saveFinishedSprint(
                project, "Selected project sprint",
                "2026-03-10T09:00:00Z",
                "2026-03-15T15:00:00Z");

        Project otherProject = createProjectEntity();
        otherProject.setName("Other project");
        otherProject = projectRepository.save(otherProject);

        saveFinishedSprint(
                otherProject, "Other project sprint",
                "2026-03-10T09:00:00Z",
                "2026-03-15T15:00:00Z");

        getComparison(project.getId(), "2026-03-01", "2026-03-20")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(project.getId()))
                .andExpect(jsonPath("$.sprints", hasSize(1)))
                .andExpect(jsonPath("$.sprints[0].sprintId")
                        .value(expected.getId()));
    }

    @Test
    void comparison_returnsEmptyListWhenNoSprintMatches() throws Exception {

        saveFinishedSprint(
                project, "Old sprint",
                "2026-03-01T09:00:00Z",
                "2026-03-05T15:00:00Z");

        getComparison(project.getId(), "2026-04-01", "2026-04-30")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(project.getId()))
                .andExpect(jsonPath("$.sprints", hasSize(0)));
    }

    @Test
    void comparison_preservesStableOrderingAfterFiltering() throws Exception {

        Sprint late = saveFinishedSprint(
                project, "Late sprint",
                "2026-03-15T09:00:00Z",
                "2026-03-18T15:00:00Z");

        Sprint earlyFirst = saveFinishedSprint(
                project, "Early first",
                "2026-03-10T09:00:00Z",
                "2026-03-14T15:00:00Z");

        Sprint earlySecond = saveFinishedSprint(
                project, "Early second",
                "2026-03-10T09:00:00Z",
                "2026-03-14T15:00:00Z");

        getComparison(project.getId(), "2026-03-10", "2026-03-20")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprints", hasSize(3)))
                .andExpect(jsonPath("$.sprints[0].sprintId")
                        .value(earlyFirst.getId()))
                .andExpect(jsonPath("$.sprints[1].sprintId")
                        .value(earlySecond.getId()))
                .andExpect(jsonPath("$.sprints[2].sprintId")
                        .value(late.getId()));
    }

    @Test
    void comparison_preservesAccessControlWhenFiltering() throws Exception {

        saveFinishedSprint(
                project, "Protected sprint",
                "2026-03-10T09:00:00Z",
                "2026-03-15T15:00:00Z");

        when(userService.getCurrentLoggedUser())
                .thenReturn(prepareAnotherUserMock());

        getComparison(project.getId(), "2026-03-01", "2026-03-20")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
                .andExpect(jsonPath("$.sprints").doesNotExist());
    }

    @Test
    void comparison_rejectsReversedDateRange() throws Exception {

        getComparison(project.getId(), "2026-03-20", "2026-03-10")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value(
                        "Parameter 'from' must not be after 'to'"));
    }

    private ResultActions getComparison(
            Integer projectId, String from, String to) throws Exception {

        entityManager.flush();
        entityManager.clear();

        MockHttpServletRequestBuilder request = get(
                "/api/scrum-project/{projectId}/sprint-comparison",
                projectId);

        if (from != null) {
            request.param("from", from);
        }

        if (to != null) {
            request.param("to", to);
        }

        return mvc.perform(request);
    }

    private Sprint saveFinishedSprint(
            Project owner, String name, String startDate, String endDate) {

        return saveSprint(
                owner, name, startDate, endDate, false, true);
    }

    private Sprint saveSprint(
            Project owner,
            String name,
            String startDate,
            String endDate,
            boolean active,
            boolean done) {

        Sprint sprint = createSprintEntity(owner, false);

        sprint.setName(name);
        sprint.setStartDate(startDate == null
                ? null : ZonedDateTime.parse(startDate));
        sprint.setEndDate(endDate == null
                ? null : ZonedDateTime.parse(endDate));
        sprint.setActive(active);
        sprint.setIsDone(done);

        return sprintRepository.save(sprint);
    }
}
