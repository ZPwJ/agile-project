package io.github.student.agile.integration;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_NOT_STARTED;
import static io.github.student.agile.resource.domain.dictionary.ReportStatus.ACTIVE_MSG;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
@EnableJpaAuditing
@AutoConfigureMockMvc
@AutoConfigureTestDatabase
@EnableAutoConfiguration(exclude= SecurityAutoConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, classes = {TestConfiguration.class})
public class ReportRestControllerIntegrationTest {
    private static final String CONTROLLER_BASE_URL = "/api/report";
    private static final ZonedDateTime START_DATE = ZonedDateTime.of(2026,12,1,0,0,0,0, ZoneId.systemDefault());

    @Autowired
    private MockMvc mvc;
    @Autowired private ProjectRepository projectRepo;
    @Autowired private SprintRepository sprintRepo;
    private Project defaultProject;

    @BeforeEach
    void setUp() {
        defaultProject = createProjectEntity();
        projectRepo.save(defaultProject);
    }

    @Test public void getReport_returnsSprintReportDTOWithStatus200() throws Exception{

        Sprint sprint = createSprint(Boolean.TRUE);

        mvc.perform(get(CONTROLLER_BASE_URL.concat("/").concat(String.valueOf(sprint.getId().intValue())))
                        .contentType(MediaType.APPLICATION_JSON))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sprintId", is(sprint.getId())))
                .andExpect(jsonPath("$.projectId", is(sprint.getProject().getId())))
                .andExpect(jsonPath("$.name", is(sprint.getName())))
                .andExpect(jsonPath("$.startTime", is(START_DATE.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))))
                .andExpect(jsonPath("$.sprintStatusDesc", is(ACTIVE_MSG)))
                .andExpect(jsonPath("$.issuesAtStart", is(0)))
                .andExpect(jsonPath("$.currentIssues", is(0)))
                .andExpect(jsonPath("$.finishedIssues", is(0)))
                .andExpect(jsonPath("$.unfinishedIssues", is(0)))
                .andExpect(jsonPath("$.velocity", is(0)))
                .andExpect(jsonPath("$.unfinishedEstimation", is(0)));
    }
    @Test public void getReport_returnsStatus400WhenSprintNotStarted() throws Exception{
        Sprint sprint = createSprint(Boolean.FALSE);

        mvc.perform(get(CONTROLLER_BASE_URL.concat("/").concat(String.valueOf(sprint.getId().intValue())))
                        .contentType(MediaType.APPLICATION_JSON))
                .andDo(print())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$", is(SPRINT_NOT_STARTED)));
    }
    @Test public void getReport_returnsStatus404WhenSprintNotFound() throws Exception{
        Sprint sprint = createSprint(Boolean.TRUE);

        mvc.perform(get(CONTROLLER_BASE_URL.concat("/").concat(String.valueOf(sprint.getId()+1)))
                        .contentType(MediaType.APPLICATION_JSON))
                .andDo(print())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$", is(SPRINT_DOES_NOT_EXISTS)));
    }
    private Sprint createSprint(Boolean active){
        Sprint sprint=createSprintEntity(defaultProject,active);
        sprint.setStartDate(START_DATE);
        return sprintRepo.save(sprint);
    }
}
