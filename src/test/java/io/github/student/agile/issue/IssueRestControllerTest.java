package io.github.student.agile.issue;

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

import static io.github.student.agile.common.exception.ExceptionMessages.ISSUE_DOES_NOT_EXISTS;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(value = IssueRestController.class, properties = "jwt.auth.converter.resource-id=agile-project-server")
@Import({SecurityConfig.class, JwtAuthConverter.class})
class IssueRestControllerTest {

    private static final String ISSUE_JSON =
            "{\"name\":\"Login\",\"projectID\":3,\"estimation\":{\"value\":5,\"unit\":\"STORY_POINTS\"}}";

    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private IssueService issueService;
    @MockBean
    private JwtDecoder jwtDecoder;

    @Test
    void createIssue_readsEstimationObjectAndReturnsCreatedTest() throws Exception {
        IssueMRO expected = IssueMRO.builder().name("Login").projectID(3).estimation(Estimation.of(5, EstimationUnit.STORY_POINTS)).build();
        when(issueService.createIssue(expected)).thenReturn(issue());

        mockMvc.perform(post("/api/issue").with(jwt()).contentType(MediaType.APPLICATION_JSON).content(ISSUE_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estimation.value").value(5))
                .andExpect(jsonPath("$.estimation.unit").value("STORY_POINTS"));
    }

    @Test
    void createIssue_estimationWithoutValueIsBadRequestTest() throws Exception {
        mockMvc.perform(post("/api/issue").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Login\",\"projectID\":3,\"estimation\":{\"unit\":\"HOURS\"}}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(issueService);
    }

    @Test
    void createIssue_plainNumberEstimationIsBadRequestTest() throws Exception {
        mockMvc.perform(post("/api/issue").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Login\",\"projectID\":3,\"estimation\":5}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(issueService);
    }

    @Test
    void createIssue_businessRuleViolationIsBadRequestWithMessageTest() throws Exception {
        when(issueService.createIssue(any())).thenThrow(new BusinessRuleException("Project already uses STORY_POINTS as estimation unit; cannot use HOURS"));

        mockMvc.perform(post("/api/issue").with(jwt()).contentType(MediaType.APPLICATION_JSON).content(ISSUE_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Project already uses STORY_POINTS as estimation unit; cannot use HOURS"));
    }

    @Test
    void updateIssueTest() throws Exception {
        when(issueService.updateIssue(any())).thenReturn(issue());

        mockMvc.perform(put("/api/issue").with(jwt()).contentType(MediaType.APPLICATION_JSON).content(ISSUE_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.issueID").value(11));
    }

    @Test
    void getIssuesByProjectTest() throws Exception {
        when(issueService.getIssuesGeneral(3)).thenReturn(List.of(IssueGeneralDTO.builder().id(11).name("Login").build()));

        mockMvc.perform(get("/api/issue").param("projectID", "3").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Login"));
    }

    @Test
    void getIssuesByProject_missingProjectIdIsBadRequestTest() throws Exception {
        mockMvc.perform(get("/api/issue").with(jwt()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Missing required parameter 'projectID'"));
    }

    @Test
    void productBacklogEndpointsTest() throws Exception {
        when(issueService.getProductBacklog(3)).thenReturn(List.of());
        when(issueService.getBacklogHistory(3)).thenReturn(List.of());

        mockMvc.perform(get("/api/issue/product-backlog").param("projectID", "3").with(jwt())).andExpect(status().isOk());
        mockMvc.perform(get("/api/issue/product-backlog-history").param("projectID", "3").with(jwt())).andExpect(status().isOk());
    }

    @Test
    void userAndSprintIssuesTest() throws Exception {
        when(issueService.getGeneralIssuesInfoByUserID()).thenReturn(List.of());
        when(issueService.getGeneralIssuesInfoBySprintID(7)).thenReturn(List.of(IssueGeneralDTO.builder().id(11).sprintID(7).build()));

        mockMvc.perform(get("/api/issue/user-assigned").with(jwt())).andExpect(status().isOk());
        mockMvc.perform(get("/api/issue/sprint/7").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sprintID").value(7));
    }

    @Test
    void getIssueDetails_notFoundTest() throws Exception {
        when(issueService.getIssueDetails(11)).thenThrow(new ResourceNotFoundException(ISSUE_DOES_NOT_EXISTS));

        mockMvc.perform(get("/api/issue/details/11").with(jwt()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(ISSUE_DOES_NOT_EXISTS));
    }

    @Test
    void deleteAndAssignmentEndpointsTest() throws Exception {
        mockMvc.perform(delete("/api/issue/11").with(jwt())).andExpect(status().isOk());
        mockMvc.perform(post("/api/issue/11/assign").with(jwt())).andExpect(status().isOk());
        mockMvc.perform(put("/api/issue/11/delete-assignment").with(jwt())).andExpect(status().isOk());

        verify(issueService).deleteIssue(11);
        verify(issueService).assignCurrentUserToIssue(11);
        verify(issueService).deleteUserToIssueAssignment(11);
    }

    @Test
    void changeIssueStatusTest() throws Exception {
        mockMvc.perform(patch("/api/issue/11/status/2").with(jwt())).andExpect(status().isOk());

        verify(issueService).changeIssueStatus(11, 2);
    }

    @Test
    void changeIssueStatus_flowViolationIsBadRequestTest() throws Exception {
        doThrow(new BusinessRuleException("flow")).when(issueService).changeIssueStatus(11, 5);

        mockMvc.perform(patch("/api/issue/11/status/5").with(jwt())).andExpect(status().isBadRequest());
    }

    @Test
    void requestWithoutTokenIsUnauthorizedTest() throws Exception {
        mockMvc.perform(get("/api/issue/details/11")).andExpect(status().isUnauthorized());
        verifyNoInteractions(issueService);
    }

    private static IssueDTO issue() {
        return IssueDTO.builder().issueID(11).name("Login").projectID(3).estimation(Estimation.of(5, EstimationUnit.STORY_POINTS)).build();
    }
}
