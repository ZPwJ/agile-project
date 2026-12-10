package io.github.student.agile.commitment;

import io.github.student.agile.common.exception.ResourceNotFoundException;
import io.github.student.agile.security.JwtAuthConverter;
import io.github.student.agile.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Set;

import static io.github.student.agile.common.exception.ExceptionMessages.RULE_DOES_NOT_EXISTS;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(value = CommitmentRuleRestController.class, properties = "jwt.auth.converter.resource-id=agile-project-server")
@Import({SecurityConfig.class, JwtAuthConverter.class})
class CommitmentRuleRestControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockBean
    private CommitmentRuleService ruleService;
    @MockBean
    private JwtDecoder jwtDecoder;

    @Test
    void getAllRulesTest() throws Exception {
        when(ruleService.getAllRules(3)).thenReturn(Set.of(rule(7, "Code reviewed")));

        mockMvc.perform(get("/api/commitment/dod/project/3").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ruleID").value(7))
                .andExpect(jsonPath("$[0].ruleName").value("Code reviewed"));
    }

    @Test
    void defineRuleTest() throws Exception {
        when(ruleService.defineRule(3, "Tests pass")).thenReturn(rule(8, "Tests pass"));

        mockMvc.perform(post("/api/commitment/dod/project/3/rule").param("rule", "Tests pass").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ruleID").value(8));
    }

    @Test
    void defineRule_missingRuleParamIsBadRequestTest() throws Exception {
        mockMvc.perform(post("/api/commitment/dod/project/3/rule").with(jwt()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Missing required parameter 'rule'"));
        verifyNoInteractions(ruleService);
    }

    @Test
    void updateRuleTest() throws Exception {
        when(ruleService.updateRule(7, "Docs updated")).thenReturn(rule(7, "Docs updated"));

        mockMvc.perform(patch("/api/commitment/dod/rule/7").param("rule", "Docs updated").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ruleName").value("Docs updated"));
    }

    @Test
    void updateRule_notFoundTest() throws Exception {
        when(ruleService.updateRule(7, "x")).thenThrow(new ResourceNotFoundException(RULE_DOES_NOT_EXISTS));

        mockMvc.perform(patch("/api/commitment/dod/rule/7").param("rule", "x").with(jwt()))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteRuleTest() throws Exception {
        mockMvc.perform(delete("/api/commitment/dod/project/3/rule/7").with(jwt())).andExpect(status().isOk());

        verify(ruleService).deleteRule(3, 7);
    }

    @Test
    void deleteAllRulesTest() throws Exception {
        mockMvc.perform(delete("/api/commitment/dod/project/3/rule").with(jwt())).andExpect(status().isOk());

        verify(ruleService).deleteAllRules(3);
    }

    private static CommitmentRuleDTO rule(int id, String name) {
        CommitmentRuleDTO dto = new CommitmentRuleDTO();
        dto.setRuleID(id);
        dto.setRuleName(name);
        return dto;
    }
}
