package io.github.student.agile.resource.service;

import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintBacklogHistory;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.SprintHistoryRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_REMOVE_BEFORE_ADD;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static java.util.Objects.isNull;

@Service
@Transactional
@RequiredArgsConstructor
public class SprintHistoryServiceImpl implements SprintHistoryService {

    private final SprintHistoryRepository historyRepository;
    private final IssueRepository issueRepository;
    private final SprintRepository sprintRepository;

    @Override
    public Issue addIssueToSprint(Issue issue, Sprint sprint, ZonedDateTime date) {
        date=roundToMicroseconds(date);
        unconnectIssueFromSprint(issue, date);
        issue.setSprint(sprint);
        SprintBacklogHistory newEntry=SprintBacklogHistory.builder()
                .sprint(sprint).issue(issue).startDate(date).build();
        Set<Issue> sprintIssues=sprint.getSprintIssues();
        if(isNull(sprintIssues)) sprintIssues= new HashSet<>(List.of(issue));
        else sprintIssues.add(issue);
        sprint.setSprintIssues(sprintIssues);
        sprintRepository.save(sprint);
        historyRepository.save(newEntry);
        return issueRepository.save(issue);
    }

    @Override
    public Issue addIssueToSprint(Integer issueId, Integer sprintId, ZonedDateTime date) {
        Issue issue = issueRepository.findById(issueId).orElseThrow(()->new RuntimeException(ISSUE_DOES_NOT_EXISTS));
        Sprint sprint = sprintRepository.findById(issueId).orElseThrow(()->new RuntimeException(SPRINT_DOES_NOT_EXISTS));
        return addIssueToSprint(issue,sprint,date);
    }

    @Override
    public Issue removeIssueFromSprint(Issue issue, ZonedDateTime date) {
        date=roundToMicroseconds(date);
        unconnectIssueFromSprint(issue, date);
        return issueRepository.save(issue);
    }

    @Override
    public Issue removeIssueFromSprint(Integer issueId, ZonedDateTime date) {
        Issue issue = issueRepository.findById(issueId).orElseThrow(()->new RuntimeException(ISSUE_DOES_NOT_EXISTS));
        return removeIssueFromSprint(issue,date);
    }

    @Override
    public List<SprintBacklogHistory> getIssuesForSprint(Integer sprintId, ZonedDateTime date) {
        return historyRepository.findAllBySprintIdAndDate(sprintId,roundToMicroseconds(date));
    }
    @Override public void deleteHistoryForSprint(Integer sprintId){
        historyRepository.deleteAllBySprintId(sprintId);
    }
    @Override public void deleteHistoryForIssue(Integer issueId){
        historyRepository.deleteAllByIssueId(issueId);
    }
    private void unconnectIssueFromSprint(Issue issue, ZonedDateTime date){
        if(historyRepository.existsByIssueIdAndStartDateAfter(issue.getId(),date)) throw new RuntimeException(ISSUE_REMOVE_BEFORE_ADD);
        List<SprintBacklogHistory> unclosed= historyRepository.findAllByIssueIdAndDate(issue.getId(),date);
        if(!unclosed.isEmpty())
        {
            unclosed.forEach(entry->{
                entry.setEndDate(date);
                Sprint sprint = entry.getSprint();
                Set<Issue> issues=sprint.getSprintIssues();
                issues.remove(issue);
                sprint.setSprintIssues(issues);
                sprintRepository.save(sprint);
                historyRepository.save(entry);
            });
        }
        Sprint sprint=issue.getSprint();
        if(!isNull(sprint)){
            Set<Issue> issues=sprint.getSprintIssues();
            if(!isNull(issues)) issues.remove(issue);
            sprint.setSprintIssues(issues);
            sprintRepository.save(sprint);
        }
        issue.setSprint(null);
    }
    private ZonedDateTime roundToMicroseconds(ZonedDateTime date){
        return date.truncatedTo(ChronoUnit.MICROS);
    }
}
