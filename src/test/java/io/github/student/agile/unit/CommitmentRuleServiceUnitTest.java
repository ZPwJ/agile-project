package io.github.student.agile.unit;

import io.github.student.agile.resource.domain.CommitmentRule;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.dto.CommitmentRuleDTO;
import io.github.student.agile.resource.mapper.CommitmentRuleDTOMapper;
import io.github.student.agile.resource.repository.CommitmentRuleRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.service.CommitmentRuleServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommitmentRuleServiceUnitTest {

    @Mock
    private CommitmentRuleRepository ruleRepository;

    @Mock
    private ProjectRepository projectRepository;

    private CommitmentRuleServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new CommitmentRuleServiceImpl(ruleRepository, projectRepository, new CommitmentRuleDTOMapper());
    }

    private CommitmentRule rule(Integer id, String text) {
        CommitmentRule rule = new CommitmentRule();
        rule.setId(id);
        rule.setRule(text);
        return rule;
    }

    private Project projectWith(CommitmentRule... rules) {
        Project project = new Project();
        Set<CommitmentRule> dod = new HashSet<>(Set.of(rules));
        project.setDod(dod);
        return project;
    }

    @Test
    void getAllRulesReturnsMappedRules() {
        when(projectRepository.findById(1)).thenReturn(Optional.of(projectWith(rule(10, "Code reviewed"))));

        Set<CommitmentRuleDTO> result = service.getAllRules(1);

        assertEquals(1, result.size());
        CommitmentRuleDTO dto = result.iterator().next();
        assertEquals(10, dto.getRuleID());
        assertEquals("Code reviewed", dto.getRuleName());
    }

    @Test
    void getAllRulesThrowsWhenProjectDoesNotExist() {
        when(projectRepository.findById(1)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> service.getAllRules(1));
    }

    @Test
    void defineRuleAddsRuleToProject() {
        Project project = projectWith();
        when(projectRepository.findById(1)).thenReturn(Optional.of(project));

        CommitmentRuleDTO result = service.defineRule(1, "Tests pass");

        assertEquals("Tests pass", result.getRuleName());
        assertEquals(1, project.getDod().size());
        verify(ruleRepository).save(any(CommitmentRule.class));
        verify(projectRepository).save(project);
    }

    @Test
    void defineRuleThrowsWhenProjectDoesNotExist() {
        when(projectRepository.findById(1)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> service.defineRule(1, "Tests pass"));
    }

    @Test
    void updateRuleChangesRuleText() {
        CommitmentRule existing = rule(5, "Old");
        when(ruleRepository.findById(5)).thenReturn(Optional.of(existing));

        CommitmentRuleDTO result = service.updateRule(5, "New");

        assertEquals("New", result.getRuleName());
        assertEquals(5, result.getRuleID());
        verify(ruleRepository).save(existing);
    }

    @Test
    void updateRuleThrowsWhenRuleDoesNotExist() {
        when(ruleRepository.findById(5)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> service.updateRule(5, "New"));
    }

    @Test
    void deleteRuleRemovesRuleFromProjectAndRepository() {
        CommitmentRule existing = rule(5, "Rule");
        Project project = projectWith(existing);
        when(projectRepository.findById(1)).thenReturn(Optional.of(project));
        when(ruleRepository.findById(5)).thenReturn(Optional.of(existing));

        service.deleteRule(1, 5);

        assertTrue(project.getDod().isEmpty());
        verify(projectRepository).save(project);
        verify(ruleRepository).deleteById(5);
    }

    @Test
    void deleteRuleThrowsWhenProjectDoesNotExist() {
        when(projectRepository.findById(1)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> service.deleteRule(1, 5));
    }

    @Test
    void deleteAllRulesClearsProjectRules() {
        Project project = projectWith(rule(1, "A"), rule(2, "B"));
        when(projectRepository.findById(1)).thenReturn(Optional.of(project));

        service.deleteAllRules(1);

        assertTrue(project.getDod().isEmpty());
        verify(projectRepository).save(project);
        verify(ruleRepository).deleteById(1);
        verify(ruleRepository).deleteById(2);
    }

    @Test
    void deleteAllRulesThrowsWhenProjectDoesNotExist() {
        when(projectRepository.findById(1)).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class, () -> service.deleteAllRules(1));
    }
}