package io.github.student.agile.dictionary;

import io.github.student.agile.security.JwtAuthConverter;
import io.github.student.agile.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(value = IssueDictionaryRestController.class, properties = "jwt.auth.converter.resource-id=agile-project-server")
@Import({SecurityConfig.class, JwtAuthConverter.class})
class IssueDictionaryRestControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private IssueTypeService issueTypeService;
    @MockBean
    private IssueStatusService issueStatusService;
    @MockBean
    private IssuePriorityService issuePriorityService;
    @MockBean
    private JwtDecoder jwtDecoder;

    @Test
    void getAllIssueTypesTest() throws Exception {
        IssueTypeEnum type = IssueTypeEnum.values()[0];
        when(issueTypeService.getAllIssueTypes()).thenReturn(List.of(new IssueType(1, type)));

        mockMvc.perform(get("/api/dictionary/type").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value(type.name()));
    }

    @Test
    void getAllIssueStatusesTest() throws Exception {
        IssueStatusEnum statusName = IssueStatusEnum.values()[0];
        when(issueStatusService.getAllIssueStatuses()).thenReturn(List.of(new IssueStatus(1, statusName)));

        mockMvc.perform(get("/api/dictionary/status").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].statusName").value(statusName.name()));
    }

    @Test
    void getAllIssuePrioritiesTest() throws Exception {
        IssuePriorityEnum priority = IssuePriorityEnum.values()[0];
        when(issuePriorityService.getAllIssuePriorities()).thenReturn(List.of(new IssuePriority(1, priority)));

        mockMvc.perform(get("/api/dictionary/priority").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].priority").value(priority.name()));
    }

    @Test
    void requestWithoutTokenIsUnauthorizedTest() throws Exception {
        mockMvc.perform(get("/api/dictionary/type")).andExpect(status().isUnauthorized());
    }
}
