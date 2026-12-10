package io.github.student.agile.dictionary;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/dictionary")
@RequiredArgsConstructor
class IssueDictionaryRestController {

    private final IssueTypeService issueTypeService;
    private final IssueStatusService issueStatusService;
    private final IssuePriorityService issuePriorityService;

    @GetMapping("/type")
    public List<IssueType> getAllIssueTypes() {
        return issueTypeService.getAllIssueTypes();
    }

    @GetMapping("/status")
    public List<IssueStatus> getAllIssueStatuses() {
        return issueStatusService.getAllIssueStatuses();
    }

    @GetMapping("/priority")
    public List<IssuePriority> getAllIssuePriorities() {
        return issuePriorityService.getAllIssuePriorities();
    }
}
