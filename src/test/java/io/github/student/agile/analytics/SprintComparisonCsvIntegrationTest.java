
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.time.ZonedDateTime;

import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.builder.UserBuilder.prepareAnotherUserMock;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@EnableAutoConfiguration(exclude = SecurityAutoConfiguration.class)
@SpringBootTest(classes = TestConfiguration.class)
@Transactional
class SprintComparisonCsvIntegrationTest {

    private static final String HEADER =
            "projectId,sprintId,sprintName,startDate,endDate,"
                    + "completedIssueCount,incompleteIssueCount,velocity\r\n";

    private static final MediaType TEXT_CSV =
            new MediaType("text", "csv", StandardCharsets.UTF_8);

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
    void export_returnsCsvWithCorrectHttpHeaders() throws Exception {

        getCsv(project.getId(), null, null)
                .andExpect(status().isOk())
                .andExpect(content().contentType(TEXT_CSV))
                .andExpect(header().string(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"sprint-comparison-project-"
                                + project.getId() + ".csv\""))
                .andExpect(content().string(HEADER));
    }

    @Test
    void export_returnsSprintData() throws Exception {

        Sprint sprint = saveSprint(
                project, "Sprint 1",
                "2026-03-01T09:00:00Z",
                "2026-03-10T15:00:00Z",
                true);

        String expected = HEADER
                + project.getId() + ","
                + sprint.getId() + ",Sprint 1,"
                + "2026-03-01T09:00:00Z,"
                + "2026-03-10T15:00:00Z,0,,0\r\n";

        getCsv(project.getId(), null, null)
                .andExpect(status().isOk())
                .andExpect(content().string(expected));
    }

    @Test
    void export_emptyProject_returnsHeaderOnly() throws Exception {

        getCsv(project.getId(), null, null)
                .andExpect(status().isOk())
                .andExpect(content().string(HEADER));
    }

    @Test
    void export_appliesDateRangeFiltering() throws Exception {

        saveSprint(
                project, "Before range",
                "2026-03-01T09:00:00Z",
                "2026-03-09T15:00:00Z",
                true);

        Sprint expected = saveSprint(
                project, "Matching sprint",
                "2026-03-10T09:00:00Z",
                "2026-03-15T15:00:00Z",
                true);

        saveSprint(
                project, "After range",
                "2026-03-21T09:00:00Z",
                "2026-03-30T15:00:00Z",
                true);

        saveSprint(
                project, "Planned sprint",
                "2026-03-12T09:00:00Z",
                null,
                false);

        String expectedCsv = HEADER
                + project.getId() + ","
                + expected.getId() + ",Matching sprint,"
                + "2026-03-10T09:00:00Z,"
                + "2026-03-15T15:00:00Z,0,,0\r\n";

        getCsv(project.getId(), "2026-03-10", "2026-03-20")
                .andExpect(status().isOk())
                .andExpect(content().string(expectedCsv));
    }

    @Test
    void export_noMatchingSprints_returnsHeaderOnly() throws Exception {

        saveSprint(
                project, "Old sprint",
                "2026-03-01T09:00:00Z",
                "2026-03-10T15:00:00Z",
                true);

        getCsv(project.getId(), "2026-04-01", "2026-04-30")
                .andExpect(status().isOk())
                .andExpect(content().string(HEADER));
    }

    @Test
    void export_excludesSprintsFromOtherProjects() throws Exception {

        Sprint expected = saveSprint(
                project, "Selected sprint",
                null, null, false);

        Project otherProject = createProjectEntity();
        otherProject.setName("Other project");
        otherProject = projectRepository.save(otherProject);

        saveSprint(
                otherProject, "Other sprint",
                null, null, false);

        String expectedCsv = HEADER
                + project.getId() + ","
                + expected.getId()
                + ",Selected sprint,,,0,0,0\r\n";

        getCsv(project.getId(), null, null)
                .andExpect(status().isOk())
                .andExpect(content().string(expectedCsv));
    }

    @Test
    void export_preservesStableSprintOrdering() throws Exception {

        Sprint late = saveSprint(
                project, "Late sprint",
                "2026-03-15T09:00:00Z",
                "2026-03-20T15:00:00Z",
                true);

        Sprint earlyFirst = saveSprint(
                project, "Early first",
                "2026-03-01T09:00:00Z",
                "2026-03-10T15:00:00Z",
                true);

        Sprint earlySecond = saveSprint(
                project, "Early second",
                "2026-03-01T09:00:00Z",
                "2026-03-10T15:00:00Z",
                true);

        String expected = HEADER
                + project.getId() + "," + earlyFirst.getId()
                + ",Early first,2026-03-01T09:00:00Z,"
                + "2026-03-10T15:00:00Z,0,,0\r\n"
                + project.getId() + "," + earlySecond.getId()
                + ",Early second,2026-03-01T09:00:00Z,"
                + "2026-03-10T15:00:00Z,0,,0\r\n"
                + project.getId() + "," + late.getId()
                + ",Late sprint,2026-03-15T09:00:00Z,"
                + "2026-03-20T15:00:00Z,0,,0\r\n";

        getCsv(project.getId(), null, null)
                .andExpect(status().isOk())
                .andExpect(content().string(expected));
    }

    @Test
    void export_preservesUtf8AndEscapesSpecialCharacters()
            throws Exception {

        Sprint sprint = saveSprint(
                project, "Zażółć, \"Test\"\r\nDruga linia",
                null, null, false);

        String expected = HEADER
                + project.getId() + ","
                + sprint.getId()
                + ",\"Zażółć, \"\"Test\"\"\r\nDruga linia\",,,0,0,0\r\n";

        byte[] response = getCsv(project.getId(), null, null)
                .andExpect(status().isOk())
                .andExpect(content().contentType(TEXT_CSV))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        assertArrayEquals(
                expected.getBytes(StandardCharsets.UTF_8),
                response);
    }

    @Test
    void export_missingProject_returns404() throws Exception {

        getCsv(Integer.MAX_VALUE, null, null)
                .andExpect(status().isNotFound())
                .andExpect(header().doesNotExist(
                        HttpHeaders.CONTENT_DISPOSITION));
    }

    @Test
    void export_userOutsideProject_returns403() throws Exception {

        saveSprint(
                project, "Protected sprint",
                null, null, false);

        when(userService.getCurrentLoggedUser())
                .thenReturn(prepareAnotherUserMock());

        getCsv(project.getId(), null, null)
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(
                        HttpHeaders.CONTENT_DISPOSITION));
    }

    private ResultActions getCsv(
            Integer projectId, String from, String to)
            throws Exception {

        entityManager.flush();
        entityManager.clear();

        MockHttpServletRequestBuilder request = get(
                "/api/scrum-project/{projectId}/sprint-comparison/csv",
                projectId);

        if (from != null) {
            request.param("from", from);
        }

        if (to != null) {
            request.param("to", to);
        }

        return mvc.perform(request);
    }

    private Sprint saveSprint(
            Project owner,
            String name,
            String startDate,
            String endDate,
            boolean done) {

        Sprint sprint = createSprintEntity(owner, false);

        sprint.setName(name);
        sprint.setStartDate(startDate == null
                ? null : ZonedDateTime.parse(startDate));
        sprint.setEndDate(endDate == null
                ? null : ZonedDateTime.parse(endDate));
        sprint.setActive(false);
        sprint.setIsDone(done);

        return sprintRepository.save(sprint);
    }
}
