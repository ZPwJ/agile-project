package io.github.student.agile.service;

import io.github.student.agile.config.TestConfiguration;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintBacklogHistory;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintHistoryRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.SprintHistoryService;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Stream;

import static io.github.student.agile.builder.IssueBuilder.createIssueEntity;
import static io.github.student.agile.builder.ProjectBuilder.createProjectEntity;
import static io.github.student.agile.builder.SprintBuilder.createSprintEntity;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_REMOVE_BEFORE_ADD;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static java.util.Objects.isNull;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(classes = TestConfiguration.class)
@Transactional
public class SprintHistoryServiceTest {
    final String SPRINT_IN_ISSUE_INCORRECT="Incorrect sprint in the issue entity";
    final String ISSUE_NOT_IN_SPRINT="The issue-sprint relationship is not visible from the sprint";
    final String WRONG_ISSUE_COUNT="Incorrect number of issues in the sprint";
    final String SPRINT_IN_HISTORY_INCORRECT="Incorrect sprint in the history entity";
    final String ISSUE_IN_HISTORY_INCORRECT="Incorrect issue in the history entity";
    final String ISSUE_IN_HISTORY_MISSING="The history list is missing some issues";
    final String WRONG_START_DATE="Incorrect start date";
    final String WRONG_END_DATE="Incorrect end date";
    final String ISSUE_IN_SPRINT="The issue-sprint relationship is still visible from the sprint";
    final String RELATIONSHIP_FULLY_DELETED="The past issue-sprint relationship is missing from history";

    @Autowired private SprintHistoryService historyService;
    @Autowired private SprintRepository sprintRepository;
    @Autowired private IssueRepository issueRepository;
    @Autowired private SprintHistoryRepository historyRepository;
    @Autowired private ProjectRepository projectRepository;
    private Sprint defaultSprint;
    private Project defaultProject;
    @BeforeEach
    void setUp() {
        Project project = createProjectEntity();
        projectRepository.save(project);
        defaultProject = project;
        Sprint sprint = createSprintEntity(project,Boolean.TRUE);
        sprintRepository.save(sprint);
        defaultSprint=sprint;
    }
    @Test public void addToSprint_happyPath(){
        //given
        Issue firstIssue = issueRepository.save(createIssueEntity());
        ZonedDateTime now=ZonedDateTime.now();
        //when
        Issue addedIssue = historyService.addIssueToSprint(firstIssue,defaultSprint, now);
        List<SprintBacklogHistory> backlog=historyRepository.findAllBySprintIdAndDate(defaultSprint.getId(),now);
        //then
        assertEquals(defaultSprint.getId(),addedIssue.getSprint().getId(),SPRINT_IN_ISSUE_INCORRECT);
        assertTrue(defaultSprint.getSprintIssues().contains(addedIssue),ISSUE_NOT_IN_SPRINT);
        assertEquals(1,backlog.size(),WRONG_ISSUE_COUNT);
        assertEquals(defaultSprint.getId(),backlog.getFirst().getSprint().getId(),SPRINT_IN_HISTORY_INCORRECT);
        assertEquals(firstIssue.getId(),backlog.getFirst().getIssue().getId(),ISSUE_IN_HISTORY_INCORRECT);
        assertEquals(now.truncatedTo(ChronoUnit.MICROS),backlog.getFirst().getStartDate(),WRONG_START_DATE);
        assertNull(backlog.getFirst().getEndDate(),WRONG_END_DATE);
    }
    @Test public void addToSprint_happyPathHasOtherIssues(){
        //given
        ZonedDateTime now=getPrecisionNow();
        Issue existingIssue = createIssueWithName("OLD");
        Issue newIssue = createIssueWithName("NEW");
        Object[] expectedIds = Stream.of(existingIssue.getId(), newIssue.getId()).sorted().toArray();
        //when
        historyService.addIssueToSprint(existingIssue,defaultSprint, now.minusDays(2));
        Issue addedIssue = historyService.addIssueToSprint(newIssue,defaultSprint, now);
        List<SprintBacklogHistory> backlog=historyRepository.findAllBySprintIdAndDate(defaultSprint.getId(),now);
        Object[] backlogIssueIds=backlog.stream().map(h->h.getIssue().getId()).sorted().toArray();
        //then
        assertEquals(defaultSprint.getId(),addedIssue.getSprint().getId(),SPRINT_IN_ISSUE_INCORRECT);
        assertEquals(2,backlog.size(),WRONG_ISSUE_COUNT);
        assertArrayEquals(expectedIds,backlogIssueIds, ISSUE_IN_HISTORY_MISSING);

    }
    @Test public void addToSprint_issueAlreadyInAnotherSprint(){
        //given
        ZonedDateTime now=getPrecisionNow();
        Sprint oldSprint=createSprintEntity(defaultProject,Boolean.FALSE);
        oldSprint=sprintRepository.save(oldSprint);
        Issue issue = issueRepository.save(createIssueEntity());
        //when
        issue= historyService.addIssueToSprint(issue,oldSprint, now.minusDays(3));
        issue = historyService.addIssueToSprint(issue,defaultSprint, now.minusDays(1));
        List<SprintBacklogHistory> defaultSprintBacklog=historyRepository.findAllBySprintIdAndDate(defaultSprint.getId(),now);
        List<SprintBacklogHistory> oldSprintBacklog=historyRepository.findAllBySprintIdAndDate(oldSprint.getId(),now);
        List<SprintBacklogHistory> oldSprintBacklogBeforeChange=historyRepository.findAllBySprintIdAndDate(oldSprint.getId(),now.minusDays(2));
        //then
        assertEquals(defaultSprint.getId(),issue.getSprint().getId(),SPRINT_IN_ISSUE_INCORRECT);
        assertEquals(1,defaultSprintBacklog.size(),WRONG_ISSUE_COUNT);
        assertEquals(0,oldSprintBacklog.size(),WRONG_ISSUE_COUNT);
        assertEquals(1,oldSprintBacklogBeforeChange.size(),WRONG_ISSUE_COUNT);
        assertEquals(now.minusDays(1).truncatedTo(ChronoUnit.MICROS),oldSprintBacklogBeforeChange.getFirst().getEndDate());
    }
    @Test public void addToSprint_exceptionWhenDateTooEarly() {
        ZonedDateTime now=getPrecisionNow();
        Issue issue = createIssueWithHistory(now,null);

        Exception ex=assertThrows(RuntimeException.class,()->historyService.addIssueToSprint(issue,defaultSprint,now.minusHours(1)));
        assertEquals(ISSUE_REMOVE_BEFORE_ADD,ex.getMessage());

        //Changes should be rolled back
        List<SprintBacklogHistory> currentBacklog=historyRepository.findAllBySprintIdAndDate(defaultSprint.getId(),now);
        //then
        assertEquals(defaultSprint.getId(),issue.getSprint().getId(),SPRINT_IN_ISSUE_INCORRECT);
        assertTrue(defaultSprint.getSprintIssues().contains(issue),ISSUE_NOT_IN_SPRINT);
        assertEquals(1,currentBacklog.size(),WRONG_ISSUE_COUNT);
        assertNull(currentBacklog.getFirst().getEndDate(),WRONG_END_DATE);
    }
    @Test public void addToSprintById_happyPath() {
        //given
        Issue issue= issueRepository.save(createIssueEntity());
        ZonedDateTime now=ZonedDateTime.now();
        //when
        Issue addedIssue = historyService.addIssueToSprint(issue,defaultSprint, now);
        List<SprintBacklogHistory> backlog=historyRepository.findAllBySprintIdAndDate(defaultSprint.getId(),now);
        //then
        assertEquals(defaultSprint.getId(),addedIssue.getSprint().getId(),SPRINT_IN_ISSUE_INCORRECT);
        assertEquals(1,backlog.size(),WRONG_ISSUE_COUNT);
        assertEquals(defaultSprint.getId(),backlog.getFirst().getSprint().getId(),SPRINT_IN_HISTORY_INCORRECT);
        assertEquals(issue.getId(),backlog.getFirst().getIssue().getId(),ISSUE_IN_HISTORY_INCORRECT);
        assertEquals(now.truncatedTo(ChronoUnit.MICROS),backlog.getFirst().getStartDate(),WRONG_START_DATE);
        assertNull(backlog.getFirst().getEndDate(),WRONG_END_DATE);
    }
    @Test public void addToSprintById_exceptionWhenIssueMissing() {
        //when
        Exception exception = assertThrows(RuntimeException.class,()->
                historyService.addIssueToSprint(1,defaultSprint.getId(),ZonedDateTime.now()));
        //then
        assertEquals(ISSUE_DOES_NOT_EXISTS, exception.getMessage());
    }
    @Test public void addToSprintById_exceptionWhenSprintMissing() {
        //given
        Issue issue= issueRepository.save(createIssueEntity());
        //when
        Exception exception = assertThrows(RuntimeException.class,()->
                historyService.addIssueToSprint(issue.getId(),defaultSprint.getId()+1,ZonedDateTime.now()));
        //then
        assertEquals(SPRINT_DOES_NOT_EXISTS, exception.getMessage());
    }
    @Test public void removeFromSprint_happyPath() {
        //given
        ZonedDateTime now=getPrecisionNow();
        Issue issue = createIssueWithHistory(now.minusHours(1),null);
        //when
        issue = historyService.removeIssueFromSprint(issue,now);
        List<SprintBacklogHistory> currentBacklog=historyRepository.findAllBySprintIdAndDate(defaultSprint.getId(),now);
        List<SprintBacklogHistory> fullHistory=historyRepository.findAllBySprintId(defaultSprint.getId());
        //then
        assertNull(issue.getSprint(),SPRINT_IN_ISSUE_INCORRECT);
        assertFalse(defaultSprint.getSprintIssues().contains(issue),ISSUE_IN_SPRINT);
        assertEquals(0,currentBacklog.size(),WRONG_ISSUE_COUNT);
        assertEquals(1,fullHistory.size(),RELATIONSHIP_FULLY_DELETED);
        assertEquals(now,fullHistory.getFirst().getEndDate(),WRONG_END_DATE);
    }
    @Test public void removeFromSprint_issueNotInSprint() {
        //given
        ZonedDateTime now=getPrecisionNow();
        Issue issue = createIssueEntity();
        issue=issueRepository.save(issue);
        //when
        issue = historyService.removeIssueFromSprint(issue,now);
        List<SprintBacklogHistory> currentBacklog=historyRepository.findAllBySprintIdAndDate(defaultSprint.getId(),now);
        //then
        assertNull(issue.getSprint(),SPRINT_IN_ISSUE_INCORRECT);
        assertFalse(defaultSprint.getSprintIssues().contains(issue),ISSUE_IN_SPRINT);
        assertEquals(0,currentBacklog.size(),WRONG_ISSUE_COUNT);
    }
    @Test public void removeFromSprint_exceptionWhenDateTooEarly() {
        ZonedDateTime now=getPrecisionNow();
        Issue issue = createIssueWithHistory(now,null);

        Exception ex=assertThrows(RuntimeException.class,()->historyService.removeIssueFromSprint(issue,now.minusHours(1)));
        assertEquals(ISSUE_REMOVE_BEFORE_ADD,ex.getMessage());

        //Changes should be rolled back
        List<SprintBacklogHistory> currentBacklog=historyRepository.findAllBySprintIdAndDate(defaultSprint.getId(),now);
        //then
        assertEquals(defaultSprint.getId(),issue.getSprint().getId(),SPRINT_IN_ISSUE_INCORRECT);
        assertTrue(defaultSprint.getSprintIssues().contains(issue),ISSUE_NOT_IN_SPRINT);
        assertEquals(1,currentBacklog.size(),WRONG_ISSUE_COUNT);
        assertNull(currentBacklog.getFirst().getEndDate(),WRONG_END_DATE);
    }
    @Test public void removeFromSprintById_happyPath() {
        //given
        ZonedDateTime now=getPrecisionNow();
        Issue issue=createIssueWithHistory(now.minusHours(1),null);
        //when
        issue = historyService.removeIssueFromSprint(issue.getId(),now);
        List<SprintBacklogHistory> currentBacklog=historyRepository.findAllBySprintIdAndDate(defaultSprint.getId(),now);
        List<SprintBacklogHistory> fullHistory=historyRepository.findAllBySprintId(defaultSprint.getId());
        //then
        assertNull(issue.getSprint(),SPRINT_IN_ISSUE_INCORRECT);
        assertFalse(defaultSprint.getSprintIssues().contains(issue),ISSUE_IN_SPRINT);
        assertEquals(0,currentBacklog.size(),WRONG_ISSUE_COUNT);
        assertEquals(1,fullHistory.size(),RELATIONSHIP_FULLY_DELETED);
        assertEquals(now,fullHistory.getFirst().getEndDate(),WRONG_END_DATE);
    }
    @Test public void removeFromSprintById_exceptionWhenIssueMissing() {
        //when
        Exception exception = assertThrows(RuntimeException.class,()->
                historyService.removeIssueFromSprint(1,ZonedDateTime.now()));
        //then
        assertEquals(ISSUE_DOES_NOT_EXISTS, exception.getMessage());
    }
    @Test public void getIssues_happyPath(){
        //given
        ZonedDateTime now = ZonedDateTime.now();
        Issue issue=createIssueWithHistory(now.minusDays(1),null);
        //when
        List<SprintBacklogHistory> history = historyService.getIssuesForSprint(defaultSprint.getId(), now);
        //then
        assertEquals(1,history.size(),WRONG_ISSUE_COUNT);
        assertEquals(issue.getId(),history.getFirst().getIssue().getId(),ISSUE_IN_HISTORY_INCORRECT);
        assertEquals(defaultSprint.getId(),history.getFirst().getSprint().getId(),SPRINT_IN_ISSUE_INCORRECT);
    }
    @Test public void getIssues_empty(){
        //when
        List<SprintBacklogHistory> history = historyService.getIssuesForSprint(defaultSprint.getId(), ZonedDateTime.now());
        //then
        assertEquals(0,history.size(),WRONG_ISSUE_COUNT);
    }
    @Test public void getIssues_beforeStart(){
        //given
        ZonedDateTime now = ZonedDateTime.now();
        createIssueWithHistory(now,null);
        //when
        List<SprintBacklogHistory> history = historyService.getIssuesForSprint(defaultSprint.getId(), now.minusDays(1));
        //then
        assertEquals(0,history.size(),WRONG_ISSUE_COUNT);
    }
    @Test public void getIssues_afterEnd(){
        //given
        ZonedDateTime now = ZonedDateTime.now();
        createIssueWithHistory(now.minusDays(3),now.minusDays(1));
        //when
        List<SprintBacklogHistory> history = historyService.getIssuesForSprint(defaultSprint.getId(), now);
        //then
        assertEquals(0,history.size(),WRONG_ISSUE_COUNT);
    }
    @Test public void getIssues_exactlyAtStart(){
        //given
        ZonedDateTime now = ZonedDateTime.now();
        createIssueWithHistory(now,null);
        //when
        List<SprintBacklogHistory> history = historyService.getIssuesForSprint(defaultSprint.getId(), now);
        //then
        assertEquals(1,history.size(),WRONG_ISSUE_COUNT);
    }
    @Test public void getIssues_exactlyAtEnd(){
        //given
        ZonedDateTime now = ZonedDateTime.now();
        createIssueWithHistory(now.minusDays(1),now);
        //when
        List<SprintBacklogHistory> history = historyService.getIssuesForSprint(defaultSprint.getId(), now);
        //then
        assertEquals(0,history.size(),WRONG_ISSUE_COUNT);
    }
    @Test public void getIssues_canSeeIssueAddedByService(){
        //given
        Issue firstIssue = issueRepository.save(createIssueEntity());
        Issue secondIssue = issueRepository.save(createIssueEntity());
        Issue thirdIssue = issueRepository.save(createIssueEntity());
        ZonedDateTime now=ZonedDateTime.now();
        //when
        Issue addedPastIssue = historyService.addIssueToSprint(firstIssue,defaultSprint, now.minusHours(1));
        Issue addedPresentIssue = historyService.addIssueToSprint(secondIssue,defaultSprint, now);
        historyService.addIssueToSprint(thirdIssue,defaultSprint, now.plusHours(1));
        List<SprintBacklogHistory> history=historyService.getIssuesForSprint(defaultSprint.getId(),now);
        Object[] expectedIssues = Stream.of(addedPastIssue.getId(),addedPresentIssue.getId()).sorted().toArray();
        //then
        assertEquals(2,history.size(),WRONG_ISSUE_COUNT);
        assertArrayEquals(expectedIssues,history.stream().map(h->h.getIssue().getId()).sorted().toArray(),ISSUE_IN_HISTORY_MISSING);
    }
    @Test public void getIssues_cantSeeIssueRemovedByService(){
        //given
        Issue firstIssue = issueRepository.save(createIssueEntity());
        ZonedDateTime now=ZonedDateTime.now();
        //when
        firstIssue = historyService.addIssueToSprint(firstIssue,defaultSprint, now.minusHours(1));
        historyService.removeIssueFromSprint(firstIssue,now);
        List<SprintBacklogHistory> issuesNow=historyService.getIssuesForSprint(defaultSprint.getId(),now);
        //then
        assertEquals(0,issuesNow.size(),WRONG_ISSUE_COUNT);
    }
    @Test public void deleteHistoryForSprint_happyPath()
    {
        //given
        ZonedDateTime now=ZonedDateTime.now();
        Issue firstIssue=createIssueWithHistory(now,null);
        //when
        historyService.deleteHistoryForSprint(defaultSprint.getId());
        List<SprintBacklogHistory> issuesNow=historyService.getIssuesForSprint(defaultSprint.getId(),now);
        //then
        assertEquals(0,issuesNow.size(),WRONG_ISSUE_COUNT);
    }
    @Test public void deleteHistoryForSprint_otherSprintsIntact()
    {
        //given
        ZonedDateTime now=ZonedDateTime.now();
        Issue firstIssue=createIssueWithHistory(now,null);
        Sprint otherSprint=createSprintEntity(defaultProject,false);
        sprintRepository.save(otherSprint);
        Issue secondIssue=createIssueEntity();
        secondIssue.setSprint(otherSprint);
        issueRepository.save(secondIssue);
        SprintBacklogHistory historyentry=SprintBacklogHistory.builder().issue(secondIssue).sprint(otherSprint)
                .startDate(now.truncatedTo(ChronoUnit.MICROS)).build();
        historyRepository.save(historyentry);

        //when
        historyService.deleteHistoryForSprint(defaultSprint.getId());
        List<SprintBacklogHistory> defaultSprintIssues=historyService.getIssuesForSprint(defaultSprint.getId(),now);
        List<SprintBacklogHistory> otherSprintIssues=historyService.getIssuesForSprint(otherSprint.getId(),now);
        //then
        assertEquals(0,defaultSprintIssues.size(),WRONG_ISSUE_COUNT);
        assertEquals(1,otherSprintIssues.size(),WRONG_ISSUE_COUNT);
    }
    @Test public void deleteHistoryForIssue_happyPath()
    {
        //given
        ZonedDateTime now=ZonedDateTime.now();
        Issue firstIssue=createIssueWithHistory(now,null);
        //when
        historyService.deleteHistoryForIssue(firstIssue.getId());
        List<SprintBacklogHistory> issuesNow=historyService.getIssuesForSprint(defaultSprint.getId(),now);
        //then
        assertEquals(0,issuesNow.size(),WRONG_ISSUE_COUNT);
    }
    @Test public void deleteHistoryForIssue_otherIssuesIntact()
    {
        //given
        ZonedDateTime now=ZonedDateTime.now();
        Issue firstIssue=createIssueWithHistory(now,null);
        Issue secondIssue=createIssueWithHistory(now,null);

        //when
        historyService.deleteHistoryForIssue(firstIssue.getId());
        List<SprintBacklogHistory> defaultSprintIssues=historyService.getIssuesForSprint(defaultSprint.getId(),now);
        //then
        assertEquals(1,defaultSprintIssues.size(),WRONG_ISSUE_COUNT);
    }
    private Issue createIssueWithName(String name){
        Issue issue = createIssueEntity();
        issue.setName(name);
        return issueRepository.save(issue);
    }
    private ZonedDateTime getPrecisionNow(){
        return ZonedDateTime.now().truncatedTo(ChronoUnit.MICROS);
    }
    private SprintBacklogHistory getDefaultHistory(Issue issue, ZonedDateTime start, ZonedDateTime end){
        SprintBacklogHistory historyentry=SprintBacklogHistory.builder().issue(issue).sprint(defaultSprint)
                .startDate(start.truncatedTo(ChronoUnit.MICROS))
                .endDate(isNull(end) ? null:end.truncatedTo(ChronoUnit.MICROS)).build();
        return historyRepository.save(historyentry);
    }
    private Issue createIssueWithHistory(ZonedDateTime start,ZonedDateTime end){
        Issue issue = createIssueEntity();
        issue.setSprint(defaultSprint);
        issue=issueRepository.save(issue);
        defaultSprint.setSprintIssues(new HashSet<>(List.of(issue)));
        sprintRepository.save(defaultSprint);
        SprintBacklogHistory history = getDefaultHistory(issue,start,end);
        return issue;
    }
}
