package io.github.student.agile.service;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.exception.definition.ResourceNotFoundException;
import io.github.student.agile.resource.domain.CommitmentRule;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.dto.CommitmentRuleDTO;
import io.github.student.agile.resource.repository.CommitmentRuleRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.service.CommitmentRuleService;
import io.github.student.agile.resource.service.UserService;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.util.Set;
import java.util.stream.Collectors;

import static io.github.student.agile.builder.CommitmentRuleBuilder.ANOTHER_RULE_NAME;
import static io.github.student.agile.builder.CommitmentRuleBuilder.RULE_NAME;
import static io.github.student.agile.builder.CommitmentRuleBuilder.UPDATED_RULE_NAME;
import static io.github.student.agile.builder.CommitmentRuleBuilder.createRuleEntity;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.UserBuilder.createCurrentLoggedInUser;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.COMMITMENT_RULE_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@SpringBootTest(classes = TestConfiguration.class)
@Transactional
public class CommitmentRuleServiceTest {

    private static final Integer FAKE_ID = -1;

    @Autowired
    private CommitmentRuleService commitmentRuleService;

    @Autowired
    private CommitmentRuleRepository ruleRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @MockBean
    private UserService userService;

    private Project defaultScrumProject;

    @BeforeEach
    void setUp() {
        when(userService.getCurrentLoggedUser()).thenReturn(createCurrentLoggedInUser());
        defaultScrumProject = projectRepository.save(createProjectEntity());
    }

    @Test
    public void getAllRules_happyPathTest() {

        //given
        addRulesToProject(defaultScrumProject, RULE_NAME, ANOTHER_RULE_NAME);

        //when
        Set<CommitmentRuleDTO> actual = commitmentRuleService.getAllRules(defaultScrumProject.getId());

        //then
        assertEquals(Set.of(RULE_NAME, ANOTHER_RULE_NAME), ruleNames(actual));
        actual.forEach(rule -> assertNotNull(rule.getRuleID()));
    }

    @Test
    public void getAllRules_returnsOnlyRulesOfGivenProjectTest() {

        //given
        Project anotherProject = projectRepository.save(createProjectEntity());
        addRulesToProject(defaultScrumProject, RULE_NAME);
        addRulesToProject(anotherProject, ANOTHER_RULE_NAME);

        //when
        Set<CommitmentRuleDTO> actual = commitmentRuleService.getAllRules(defaultScrumProject.getId());

        //then
        assertEquals(Set.of(RULE_NAME), ruleNames(actual));
    }

    @Test
    public void getAllRules_returnsEmptySetForProjectWithoutRulesTest() {

        //when
        Set<CommitmentRuleDTO> actual = commitmentRuleService.getAllRules(defaultScrumProject.getId());

        //then
        assertTrue(actual.isEmpty());
    }

    @Test
    public void getAllRules_throwsProjectDoesNotExistsExceptionTest() {

        //when
        Exception exception = assertThrows(ResourceNotFoundException.class, () -> commitmentRuleService.getAllRules(FAKE_ID));

        //then
        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    public void defineRule_happyPathTest() {

        //given
        long expectedRulesAmount = ruleRepository.count() + 1;

        //when
        CommitmentRuleDTO actual = commitmentRuleService.defineRule(defaultScrumProject.getId(), RULE_NAME);

        //then
        assertNotNull(actual.getRuleID());
        assertEquals(RULE_NAME, actual.getRuleName());
        assertEquals(expectedRulesAmount, ruleRepository.count());
        assertEquals(Set.of(RULE_NAME), ruleNames(commitmentRuleService.getAllRules(defaultScrumProject.getId())));
    }

    @Test
    public void defineRule_keepsExistingRulesOfProjectTest() {

        //given
        addRulesToProject(defaultScrumProject, RULE_NAME);

        //when
        commitmentRuleService.defineRule(defaultScrumProject.getId(), ANOTHER_RULE_NAME);

        //then
        assertEquals(Set.of(RULE_NAME, ANOTHER_RULE_NAME), ruleNames(commitmentRuleService.getAllRules(defaultScrumProject.getId())));
    }

    @Test
    public void defineRule_throwsProjectDoesNotExistsExceptionTest() {

        //given
        long expectedRulesAmount = ruleRepository.count();

        //when
        Exception exception = assertThrows(ResourceNotFoundException.class, () -> commitmentRuleService.defineRule(FAKE_ID, RULE_NAME));

        //then
        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
        assertEquals(expectedRulesAmount, ruleRepository.count());
    }

    @Test
    public void updateRule_happyPathTest() {

        //given
        CommitmentRuleDTO rule = commitmentRuleService.defineRule(defaultScrumProject.getId(), RULE_NAME);

        //when
        CommitmentRuleDTO actual = commitmentRuleService.updateRule(rule.getRuleID(), UPDATED_RULE_NAME);

        //then
        assertEquals(rule.getRuleID(), actual.getRuleID());
        assertEquals(UPDATED_RULE_NAME, actual.getRuleName());
        assertEquals(UPDATED_RULE_NAME, ruleRepository.findById(rule.getRuleID()).orElseThrow().getRule());
    }

    @Test
    public void updateRule_throwsWhenRuleDoesNotExistTest() {

        //when
        Exception exception = assertThrows(ResourceNotFoundException.class, () -> commitmentRuleService.updateRule(FAKE_ID, UPDATED_RULE_NAME));

        //then
        assertEquals(COMMITMENT_RULE_DOES_NOT_EXISTS, exception.getMessage());
    }

    @Test
    public void deleteRule_happyPathTest() {

        //given
        CommitmentRuleDTO ruleToDelete = commitmentRuleService.defineRule(defaultScrumProject.getId(), RULE_NAME);
        CommitmentRuleDTO ruleToKeep = commitmentRuleService.defineRule(defaultScrumProject.getId(), ANOTHER_RULE_NAME);

        //when
        commitmentRuleService.deleteRule(defaultScrumProject.getId(), ruleToDelete.getRuleID());

        //then
        assertFalse(ruleRepository.existsById(ruleToDelete.getRuleID()));
        assertTrue(ruleRepository.existsById(ruleToKeep.getRuleID()));
        assertEquals(Set.of(ANOTHER_RULE_NAME), ruleNames(commitmentRuleService.getAllRules(defaultScrumProject.getId())));
    }

    @Test
    public void deleteRule_throwsProjectDoesNotExistsExceptionTest() {

        //given
        CommitmentRuleDTO rule = commitmentRuleService.defineRule(defaultScrumProject.getId(), RULE_NAME);

        //when
        Exception exception = assertThrows(ResourceNotFoundException.class, () -> commitmentRuleService.deleteRule(FAKE_ID, rule.getRuleID()));

        //then
        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
        assertTrue(ruleRepository.existsById(rule.getRuleID()));
    }

    @Test
    public void deleteRule_throwsWhenRuleDoesNotExistTest() {

        //given
        addRulesToProject(defaultScrumProject, RULE_NAME);

        //when
        Exception exception = assertThrows(ResourceNotFoundException.class, () -> commitmentRuleService.deleteRule(defaultScrumProject.getId(), FAKE_ID));

        //then
        assertEquals(COMMITMENT_RULE_DOES_NOT_EXISTS, exception.getMessage());
        assertEquals(Set.of(RULE_NAME), ruleNames(commitmentRuleService.getAllRules(defaultScrumProject.getId())));
    }

    @Test
    public void deleteAllRules_happyPathTest() {

        //given
        CommitmentRuleDTO firstRule = commitmentRuleService.defineRule(defaultScrumProject.getId(), RULE_NAME);
        CommitmentRuleDTO secondRule = commitmentRuleService.defineRule(defaultScrumProject.getId(), ANOTHER_RULE_NAME);

        //when
        commitmentRuleService.deleteAllRules(defaultScrumProject.getId());

        //then
        assertTrue(commitmentRuleService.getAllRules(defaultScrumProject.getId()).isEmpty());
        assertFalse(ruleRepository.existsById(firstRule.getRuleID()));
        assertFalse(ruleRepository.existsById(secondRule.getRuleID()));
    }

    @Test
    public void deleteAllRules_keepsRulesOfOtherProjectsTest() {

        //given
        Project anotherProject = projectRepository.save(createProjectEntity());
        commitmentRuleService.defineRule(defaultScrumProject.getId(), RULE_NAME);
        CommitmentRuleDTO otherProjectRule = commitmentRuleService.defineRule(anotherProject.getId(), ANOTHER_RULE_NAME);

        //when
        commitmentRuleService.deleteAllRules(defaultScrumProject.getId());

        //then
        assertTrue(ruleRepository.existsById(otherProjectRule.getRuleID()));
        assertEquals(Set.of(ANOTHER_RULE_NAME), ruleNames(commitmentRuleService.getAllRules(anotherProject.getId())));
    }

    @Test
    public void deleteAllRules_throwsProjectDoesNotExistsExceptionTest() {

        //when
        Exception exception = assertThrows(ResourceNotFoundException.class, () -> commitmentRuleService.deleteAllRules(FAKE_ID));

        //then
        assertEquals(PROJECT_DOES_NOT_EXISTS, exception.getMessage());
    }

    private void addRulesToProject(Project project, String... rules) {
        for (String rule : rules) {
            CommitmentRule savedRule = ruleRepository.save(createRuleEntity(rule));
            project.getDod().add(savedRule);
        }
        projectRepository.save(project);
    }

    private Set<String> ruleNames(Set<CommitmentRuleDTO> rules) {
        return rules.stream()
                .map(CommitmentRuleDTO::getRuleName)
                .collect(Collectors.toSet());
    }
}
