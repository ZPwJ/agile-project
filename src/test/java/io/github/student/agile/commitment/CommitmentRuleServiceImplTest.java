package io.github.student.agile.commitment;

import io.github.student.agile.project.Project;
import io.github.student.agile.project.ProjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static io.github.student.agile.common.exception.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static io.github.student.agile.common.exception.ExceptionMessages.RULE_DOES_NOT_EXISTS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommitmentRuleServiceImplTest {

    private static final int PROJECT_ID = 3;
    private static final int RULE_ID = 7;

    @Mock
    private CommitmentRuleRepository ruleRepository;
    @Mock
    private ProjectRepository projectRepository;

    private CommitmentRuleServiceImpl service;
    private Project project;
    private CommitmentRule rule;

    @BeforeEach
    void setUp() {
        service = new CommitmentRuleServiceImpl(ruleRepository, projectRepository, new CommitmentRuleDTOMapper());
        rule = new CommitmentRule(RULE_ID, "Code reviewed");
        project = Project.builder().id(PROJECT_ID).dod(new HashSet<>(Set.of(rule))).build();
    }

    @Test
    void getAllRulesTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));

        Set<CommitmentRuleDTO> rules = service.getAllRules(PROJECT_ID);

        assertEquals(1, rules.size());
        CommitmentRuleDTO dto = rules.iterator().next();
        assertEquals(RULE_ID, dto.getRuleID());
        assertEquals("Code reviewed", dto.getRuleName());
    }

    @Test
    void getAllRules_throwsProjectDoesNotExistExceptionTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());

        Exception exception = assertThrows(RuntimeException.class, () -> service.getAllRules(PROJECT_ID));

        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    void defineRuleTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));

        CommitmentRuleDTO defined = service.defineRule(PROJECT_ID, "Tests pass");

        ArgumentCaptor<CommitmentRule> saved = ArgumentCaptor.forClass(CommitmentRule.class);
        verify(ruleRepository).save(saved.capture());
        assertEquals("Tests pass", defined.getRuleName());
        assertEquals(2, project.getDod().size());
        assertTrue(project.getDod().contains(saved.getValue()));
        verify(projectRepository).save(project);
    }

    @Test
    void defineRule_throwsProjectDoesNotExistExceptionTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());

        Exception exception = assertThrows(RuntimeException.class, () -> service.defineRule(PROJECT_ID, "Tests pass"));

        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
        verify(ruleRepository, never()).save(any());
    }

    @Test
    void updateRuleTest() {
        when(ruleRepository.findById(RULE_ID)).thenReturn(Optional.of(rule));

        CommitmentRuleDTO updated = service.updateRule(RULE_ID, "Docs updated");

        assertEquals(RULE_ID, updated.getRuleID());
        assertEquals("Docs updated", updated.getRuleName());
        verify(ruleRepository).save(rule);
    }

    @Test
    void updateRule_throwsRuleDoesNotExistExceptionTest() {
        when(ruleRepository.findById(RULE_ID)).thenReturn(Optional.empty());

        Exception exception = assertThrows(RuntimeException.class, () -> service.updateRule(RULE_ID, "Docs updated"));

        assertEquals(RULE_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    void deleteRuleTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(ruleRepository.findById(RULE_ID)).thenReturn(Optional.of(rule));

        service.deleteRule(PROJECT_ID, RULE_ID);

        assertTrue(project.getDod().isEmpty());
        verify(projectRepository).save(project);
        verify(ruleRepository).deleteById(RULE_ID);
    }

    @Test
    void deleteRule_throwsRuleDoesNotExistExceptionTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(ruleRepository.findById(RULE_ID)).thenReturn(Optional.empty());

        Exception exception = assertThrows(RuntimeException.class, () -> service.deleteRule(PROJECT_ID, RULE_ID));

        assertEquals(RULE_DOES_NOT_EXISTS, exception.getMessage());
        verify(ruleRepository, never()).deleteById(any());
    }

    @Test
    void deleteAllRulesTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));

        service.deleteAllRules(PROJECT_ID);

        assertTrue(project.getDod().isEmpty());
        verify(projectRepository).save(project);
        verify(ruleRepository).deleteById(RULE_ID);
    }

    @Test
    void deleteAllRules_throwsProjectDoesNotExistExceptionTest() {
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());

        Exception exception = assertThrows(RuntimeException.class, () -> service.deleteAllRules(PROJECT_ID));

        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }
}
