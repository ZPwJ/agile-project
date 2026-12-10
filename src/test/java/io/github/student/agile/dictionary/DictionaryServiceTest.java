package io.github.student.agile.dictionary;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DictionaryServiceTest {

    @Mock
    private IssueTypeRepository issueTypeRepository;
    @Mock
    private IssueStatusRepository issueStatusRepository;
    @Mock
    private IssuePriorityRepository issuePriorityRepository;

    @InjectMocks
    private IssueTypeServiceImpl issueTypeService;
    @InjectMocks
    private IssueStatusServiceImpl issueStatusService;
    @InjectMocks
    private IssuePriorityServiceImpl issuePriorityService;

    @Test
    void getAllIssueTypesTest() {
        List<IssueType> types = List.of(new IssueType(1, IssueTypeEnum.values()[0]));
        when(issueTypeRepository.findAll()).thenReturn(types);

        assertEquals(types, issueTypeService.getAllIssueTypes());
    }

    @Test
    void getAllIssueStatusesTest() {
        List<IssueStatus> statuses = List.of(new IssueStatus(1, IssueStatusEnum.values()[0]));
        when(issueStatusRepository.findAll()).thenReturn(statuses);

        assertEquals(statuses, issueStatusService.getAllIssueStatuses());
    }

    @Test
    void getAllIssuePrioritiesTest() {
        List<IssuePriority> priorities = List.of(new IssuePriority(1, IssuePriorityEnum.values()[0]));
        when(issuePriorityRepository.findAll()).thenReturn(priorities);

        assertEquals(priorities, issuePriorityService.getAllIssuePriorities());
    }
}
