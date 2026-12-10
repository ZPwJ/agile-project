package io.github.student.agile.sprint;

import io.github.student.agile.common.exception.BusinessRuleException;
import io.github.student.agile.common.exception.ResourceNotFoundException;
import io.github.student.agile.security.JwtAuthConverter;
import io.github.student.agile.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static io.github.student.agile.common.exception.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(value = SprintRestController.class, properties = "jwt.auth.converter.resource-id=agile-project-server")
@Import({SecurityConfig.class, JwtAuthConverter.class})
class SprintRestControllerTest {

    private static final String SPRINT_JSON = "{\"id\":2,\"name\":\"Sprint 1\",\"projectID\":9}";

    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private SprintService sprintService;
    @MockBean
    private JwtDecoder jwtDecoder;

    @Test
    void getActiveSprintTest() throws Exception {
        when(sprintService.getActiveSprint(9)).thenReturn(sprint());

        mockMvc.perform(get("/api/sprint/active/9").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Sprint 1"));
    }

    @Test
    void getNonActivatedSprintsTest() throws Exception {
        when(sprintService.getAllNonActivatedSprints(9)).thenReturn(List.of(sprint()));

        mockMvc.perform(get("/api/sprint/non-activated/9").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(2));
    }

    @Test
    void createSprintTest() throws Exception {
        when(sprintService.createSprint(any())).thenReturn(sprint());

        mockMvc.perform(post("/api/sprint").with(jwt()).contentType(MediaType.APPLICATION_JSON).content(SPRINT_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.projectID").value(9));
    }

    @Test
    void updateSprintTest() throws Exception {
        when(sprintService.updateSprint(sprint())).thenReturn(sprint());

        mockMvc.perform(put("/api/sprint").with(jwt()).contentType(MediaType.APPLICATION_JSON).content(SPRINT_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(2));
    }

    @Test
    void addIssueToSprintPassesIdsInServiceOrderTest() throws Exception {
        mockMvc.perform(post("/api/sprint/2/issue/5").with(jwt())).andExpect(status().isOk());

        verify(sprintService).addIssueToSprint(5, 2);
    }

    @Test
    void deleteIssueFromSprintTest() throws Exception {
        mockMvc.perform(delete("/api/sprint/2/issue/delete/5").with(jwt())).andExpect(status().isOk());

        verify(sprintService).deleteIssueFromSprint(2, 5);
    }

    @Test
    void deleteSprintTest() throws Exception {
        mockMvc.perform(delete("/api/sprint/2").with(jwt())).andExpect(status().isOk());

        verify(sprintService).deleteSprint(2);
    }

    @Test
    void startSprintTest() throws Exception {
        mockMvc.perform(patch("/api/sprint/start/2").with(jwt())).andExpect(status().isOk());

        verify(sprintService).startSprint(2);
    }

    @Test
    void startSprint_businessRuleViolationIsBadRequestTest() throws Exception {
        doThrow(new BusinessRuleException("Another sprint is active")).when(sprintService).startSprint(2);

        mockMvc.perform(patch("/api/sprint/start/2").with(jwt()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Another sprint is active"));
    }

    @Test
    void stopSprintTest() throws Exception {
        mockMvc.perform(patch("/api/sprint/project/9/stop").with(jwt())).andExpect(status().isOk());

        verify(sprintService).stopSprint(9);
    }

    @Test
    void stopSprint_notFoundTest() throws Exception {
        doThrow(new ResourceNotFoundException(SPRINT_DOES_NOT_EXISTS)).when(sprintService).stopSprint(9);

        mockMvc.perform(patch("/api/sprint/project/9/stop").with(jwt()))
                .andExpect(status().isNotFound());
    }

    private static SprintDTO sprint() {
        return SprintDTO.builder().id(2).name("Sprint 1").projectID(9).build();
    }
}
