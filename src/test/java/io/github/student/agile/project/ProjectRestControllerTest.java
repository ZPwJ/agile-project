package io.github.student.agile.project;

import io.github.student.agile.common.exception.ResourceNotFoundException;
import io.github.student.agile.security.JwtAuthConverter;
import io.github.student.agile.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static io.github.student.agile.common.exception.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(value = ProjectRestController.class, properties = "jwt.auth.converter.resource-id=agile-project-server")
@Import({SecurityConfig.class, JwtAuthConverter.class})
class ProjectRestControllerTest {

    private static final String PROJECT_JSON = "{\"projectID\":1,\"name\":\"Agile\",\"description\":\"desc\",\"projectGoal\":\"goal\"}";

    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private ProjectService projectService;
    @MockBean
    private JwtDecoder jwtDecoder;

    @Test
    void getAllProjectsTest() throws Exception {
        when(projectService.getAllProjects()).thenReturn(List.of(new ProjectDTO(1, "Agile", "desc", "goal")));

        mockMvc.perform(get("/api/scrum-project").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].projectID").value(1))
                .andExpect(jsonPath("$[0].name").value("Agile"));
    }

    @Test
    void requestWithoutTokenIsUnauthorizedTest() throws Exception {
        mockMvc.perform(get("/api/scrum-project")).andExpect(status().isUnauthorized());
        verifyNoInteractions(projectService);
    }

    @Test
    void getProjectDetailsTest() throws Exception {
        ProjectDetailsDTO details = new ProjectDetailsDTO();
        details.setProjectID(1);
        details.setName("Agile");
        when(projectService.getProjectDetails(1)).thenReturn(details);

        mockMvc.perform(get("/api/scrum-project/1").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Agile"));
    }

    @Test
    void getProjectDetails_notFoundTest() throws Exception {
        when(projectService.getProjectDetails(9)).thenThrow(new ResourceNotFoundException(PROJECT_DOES_NOT_EXISTS));

        mockMvc.perform(get("/api/scrum-project/9").with(jwt()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(PROJECT_DOES_NOT_EXISTS));
    }

    @Test
    void createProject_asScrumMasterTest() throws Exception {
        when(projectService.createProject(any())).thenReturn(new ProjectDTO(1, "Agile", "desc", "goal"));

        mockMvc.perform(post("/api/scrum-project").with(scrumMaster())
                        .contentType(MediaType.APPLICATION_JSON).content(PROJECT_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.projectID").value(1));
    }

    @Test
    void createProject_withoutScrumMasterRoleIsForbiddenTest() throws Exception {
        mockMvc.perform(post("/api/scrum-project").with(jwt())
                        .contentType(MediaType.APPLICATION_JSON).content(PROJECT_JSON))
                .andExpect(status().isForbidden());
        verifyNoInteractions(projectService);
    }

    @Test
    void updateProjectTest() throws Exception {
        ProjectDTO project = new ProjectDTO(1, "Agile", "desc", "goal");
        when(projectService.updateProject(project)).thenReturn(project);

        mockMvc.perform(put("/api/scrum-project").with(scrumMaster())
                        .contentType(MediaType.APPLICATION_JSON).content(PROJECT_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectGoal").value("goal"));
    }

    @Test
    void deleteProjectTest() throws Exception {
        when(projectService.deleteProject(1)).thenReturn(new ProjectDTO(1, "Agile", "desc", "goal"));

        mockMvc.perform(delete("/api/scrum-project/1").with(scrumMaster()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectID").value(1));
    }

    @Test
    void associateUserWithProjectTest() throws Exception {
        mockMvc.perform(post("/api/scrum-project/user-association").with(scrumMaster())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"a@test.com\",\"projectID\":1}"))
                .andExpect(status().isOk());

        verify(projectService).associateUserWithProject("a@test.com", 1);
    }

    @Test
    void deleteUserFromProjectTest() throws Exception {
        mockMvc.perform(delete("/api/scrum-project/delete-user").with(scrumMaster())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"userUUID\":\"uuid-1\",\"projectID\":1}"))
                .andExpect(status().isOk());

        verify(projectService).deleteUserFromProject("uuid-1", 1);
    }

    private static RequestPostProcessor scrumMaster() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_sm"));
    }
}
