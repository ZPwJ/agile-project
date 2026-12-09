package io.github.student.agile.resource.service;

import io.github.student.agile.exception.definition.IssueProjectMismatchException;
import io.github.student.agile.exception.definition.IssueSprintMismatchException;
import io.github.student.agile.exception.definition.NullIdentifierException;
import io.github.student.agile.exception.definition.SprintAlreadyFinishedException;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintIssueSnapshot;
import io.github.student.agile.resource.domain.SprintScopeEvent;
import io.github.student.agile.resource.domain.dictionary.SprintScopeEventType;
import io.github.student.agile.resource.dto.SprintDTO;
import io.github.student.agile.resource.mapper.SprintDTOMapper;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.repository.SprintIssueSnapshotRepository;
import io.github.student.agile.resource.repository.SprintScopeEventRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.tuple.Pair;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.ACTIVE_SPRINT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.EMPTY_SPRINT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_ALREADY_HAS_SPRINT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.ISSUE_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.NO_ACTIVE_SPRINT_IN_PROJECT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_ALREADY_STARTED;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_NAME_NOT_UNIQUE;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_START_DATE_IN_THE_FUTURE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.TO_DO;
import static io.github.student.agile.resource.domain.dictionary.SprintScopeEventType.ADDED;
import static io.github.student.agile.resource.domain.dictionary.SprintScopeEventType.REMOVED;
import static io.github.student.agile.resource.domain.dictionary.SprintScopeEventType.START;
import static io.github.student.agile.utils.DateUtils.reduceTimeFromZonedDateTime;
import static io.github.student.agile.utils.collection.CollectionsUtils.splitSetIntoTwoSubSets;
import static java.lang.Boolean.FALSE;
import static java.lang.Boolean.TRUE;
import static java.util.Objects.isNull;
import static java.util.Optional.ofNullable;

@Service
@Transactional
@RequiredArgsConstructor
public class SprintServiceImpl implements SprintService {

    private static final String DATES_VALID = "Dates are valid";

    private final SprintRepository sprintRepository;
    private final IssueRepository issueRepository;
    private final ProjectRepository projectRepository;
    private final IssueStatusRepository issueStatusRepository;
    private final SprintDTOMapper sprintDTOMapper;
    private final SprintIssueSnapshotRepository sprintIssueSnapshotRepository;
    private final SprintScopeEventRepository sprintScopeEventRepository;
    private final Clock clock;

    @Override
    public SprintDTO getActiveSprint(Integer projectID) {

        Project project = projectRepository.findById(projectID)
                .orElseThrow(() -> new RuntimeException(PROJECT_DOES_NOT_EXISTS));

        if (sprintRepository.findByActiveAndProject(TRUE, project).isPresent()) {
            return sprintDTOMapper.map(sprintRepository.findByActiveAndProject(TRUE, project).get());
        }
        return null;
    }

    @Override
    public List<SprintDTO> getAllNonActivatedSprints(Integer projectID) {

        Project project = projectRepository.findById(projectID)
                .orElseThrow(() -> new RuntimeException(PROJECT_DOES_NOT_EXISTS));

        if (sprintRepository.findAllByActiveAndIsDoneAndProject(FALSE, FALSE, project).isEmpty()) {
            return new ArrayList<>();
        }

        return sprintRepository.findAllByActiveAndIsDoneAndProject(FALSE, FALSE, project)
                .get()
                .stream()
                .map(sprintDTOMapper::map)
                .collect(Collectors.toList());
    }

    @Override
    public SprintDTO createSprint(SprintDTO sprintDTO) {

        Project project = projectRepository.findById(sprintDTO.getProjectID())
                .orElseThrow(() -> new RuntimeException(PROJECT_DOES_NOT_EXISTS));

        if (sprintRepository.existsByNameAndProject(sprintDTO.getName(), project)) {
            throw new RuntimeException(SPRINT_NAME_NOT_UNIQUE);
        }

        Sprint sprint = Sprint.builder()
                .name(sprintDTO.getName())
                .startDate(sprintDTO.getStartTime())
                .sprintIssues(new HashSet<>())
                .sprintGoal(sprintDTO.getSprintGoal())
                .active(FALSE)
                .isDone(FALSE)
                .project(project)
                .build();
        sprintRepository.save(sprint);
        return sprintDTOMapper.map(sprint);
    }

    @Override
    public SprintDTO updateSprint(SprintDTO sprintDTO) {

        Project project = projectRepository.findById(sprintDTO.getProjectID())
                .orElseThrow(() -> new RuntimeException(PROJECT_DOES_NOT_EXISTS));

        Sprint updated = sprintRepository.findById(sprintDTO.getId())
                .orElseThrow(() -> new RuntimeException(SPRINT_DOES_NOT_EXISTS));

        if (!updated.getName().equals(sprintDTO.getName())) {
            if (sprintRepository.existsByNameAndProject(sprintDTO.getName(), project)) {
                throw new RuntimeException(SPRINT_NAME_NOT_UNIQUE);
            }
        }

        updated.setName(sprintDTO.getName());
        updated.setSprintGoal(sprintDTO.getSprintGoal());
        updated.setStartDate(sprintDTO.getStartTime());

        sprintRepository.save(updated);
        return sprintDTOMapper.map(updated);
    }

    @Override
    public void deleteSprint(Integer sprintID) {

        Sprint sprintToBeDeleted = sprintRepository.findById(sprintID)
                .orElseThrow(() -> new RuntimeException(SPRINT_DOES_NOT_EXISTS));

        if (!sprintToBeDeleted.getSprintIssues().isEmpty()) {
            List<Issue> issues = issueRepository.findAllBySprint(sprintToBeDeleted)
                    .stream()
                    .peek(sprint -> sprint.setSprint(null))
                    .toList();
            issueRepository.saveAll(issues);
        }

        sprintToBeDeleted.setSprintIssues(new HashSet<>());
        sprintRepository.save(sprintToBeDeleted);

        sprintRepository.deleteById(sprintID);
    }

    @Override
    public void addIssueToSprint(Integer issueID, Integer sprintID) {

        Issue issue = issueRepository.findById(issueID)
                .orElseThrow(() -> new RuntimeException(ISSUE_DOES_NOT_EXISTS));
        Sprint sprint = sprintRepository.findById(sprintID)
                .orElseThrow(() -> new RuntimeException(SPRINT_DOES_NOT_EXISTS));
        requireUnfinishedSprint(sprint);
        if (!isNull(issue.getSprint())) {
            throw new RuntimeException(ISSUE_ALREADY_HAS_SPRINT);
        }

        Integer issueProjectId = issue.getProjectID();
        if (issueProjectId == null || !issueProjectId.equals(sprint.getProject().getId())) {
            throw new IssueProjectMismatchException();
        }

        Set<Issue> sprintIssues;
        if (isNull(sprint.getSprintIssues())) {
            sprintIssues = new HashSet<>(List.of(issue));
        } else {
            sprintIssues = sprint.getSprintIssues();
            sprintIssues.add(issue);
        }
        sprint.setSprintIssues(sprintIssues);
        sprintRepository.save(sprint);

        issue.setSprint(sprint);
        issueRepository.save(issue);

        if (TRUE.equals(sprint.getActive())) {
            sprintScopeEventRepository.save(createScopeEvent(sprint, issue, ADDED, ZonedDateTime.now(clock)));
        }
    }

    @Override
    public void deleteIssueFromSprint(Integer sprintID, Integer issueID) {

        Sprint sprint = sprintRepository.findById(sprintID)
                .orElseThrow(() -> new RuntimeException(SPRINT_DOES_NOT_EXISTS));
        Issue issue = issueRepository.findById(issueID)
                .orElseThrow(() -> new RuntimeException(ISSUE_DOES_NOT_EXISTS));
        Sprint assignedSprint = issue.getSprint();
        if (assignedSprint == null || !sprint.getId().equals(assignedSprint.getId())) {
            throw new IssueSprintMismatchException();
        }

        Set<Issue> sprintIssues = sprint.getSprintIssues();
        sprintIssues.remove(issue);
        sprint.setSprintIssues(sprintIssues);
        sprintRepository.save(sprint);

        issue.setSprint(null);
        issueRepository.save(issue);

        if (TRUE.equals(sprint.getActive())) {
            sprintScopeEventRepository.save(createScopeEvent(sprint, issue, REMOVED, ZonedDateTime.now(clock)));
        }
    }

    @Override
    public void startSprint(Integer sprintID) {

        Sprint updated = sprintRepository.findById(ofNullable(sprintID).orElseThrow(NullIdentifierException::new))
                .orElseThrow(() -> new IllegalArgumentException(SPRINT_DOES_NOT_EXISTS));

        requireUnfinishedSprint(updated);
        if(sprintRepository.findByActiveAndProject(TRUE, updated.getProject()).isPresent()) {
            throw new RuntimeException(ACTIVE_SPRINT_EXISTS);
        }

        if (updated.getSprintIssues().isEmpty()) {
            throw new RuntimeException(EMPTY_SPRINT);
        }

        Pair<Boolean, String> validationResult = validateSprintDatesForStart(updated);
        if (!validationResult.getKey()) {
            throw new RuntimeException(validationResult.getValue());
        }

        if (isNull(updated.getStartDate())) {
            updated.setStartDate(ZonedDateTime.now());
        }

        updated.setActive(TRUE);
        sprintRepository.save(updated);

        ZonedDateTime startedAt = ZonedDateTime.now(clock);
        List<SprintScopeEvent> startEvents = updated.getSprintIssues().stream()
                .map(issue -> createScopeEvent(updated, issue, START, startedAt))
                .toList();
        sprintScopeEventRepository.saveAll(startEvents);
    }

    private void requireUnfinishedSprint(Sprint sprint) {
        if (TRUE.equals(sprint.getIsDone())) {
            throw new SprintAlreadyFinishedException();
        }
    }

    private SprintScopeEvent createScopeEvent(Sprint sprint, Issue issue, SprintScopeEventType type, ZonedDateTime occurredAt) {
        return SprintScopeEvent.builder()
                .sprintId(sprint.getId())
                .issueId(issue.getId())
                .type(type)
                .estimation(ofNullable(issue.getEstimation()).orElse(0))
                .occurredAt(occurredAt)
                .build();
    }

    @Override
    public void stopSprint(Integer projectID) {

        Project project = projectRepository.findById(projectID)
                .orElseThrow(() -> new RuntimeException(PROJECT_DOES_NOT_EXISTS));

        Sprint updated = sprintRepository.findByActiveAndProject(TRUE, project)
                .orElseThrow(() -> new RuntimeException(NO_ACTIVE_SPRINT_IN_PROJECT));

        Pair<Set<Issue>, Set<Issue>> dividedSet = splitSetIntoTwoSubSets(
                updated.getSprintIssues(),
                issue -> issue.getIssueStatus() != null
                        && issue.getIssueStatus().getId().equals(DONE.getStatusID())
        );
        Set<Issue> doneIssues = dividedSet.getKey();
        Set<Issue> uncompletedIssues = dividedSet.getValue();

        ZonedDateTime snapshotDate = ZonedDateTime.now();
        List<SprintIssueSnapshot> snapshots = updated.getSprintIssues().stream()
                .map(issue -> SprintIssueSnapshot.builder()
                        .sprintId(updated.getId())
                        .issueId(issue.getId())
                        .issueName(issue.getName())
                        .estimation(issue.getEstimation())
                        .completed(doneIssues.contains(issue))
                        .statusName(issue.getIssueStatus() == null
                                || issue.getIssueStatus().getStatusName() == null
                                ? null
                                : issue.getIssueStatus().getStatusName().name())
                        .completedAt(issue.getCompletedAt())
                        .snapshotDate(snapshotDate)
                        .build())
                .toList();
        sprintIssueSnapshotRepository.saveAll(snapshots);

        doneIssues.forEach(issue -> {
            issue.setSprint(null);
            issueRepository.save(issue);
        });

        uncompletedIssues.forEach(issue -> {
            issue.setSprint(null);
            issue.setIssueStatus(issueStatusRepository.findById(TO_DO.getStatusID()).orElseThrow());
            issueRepository.save(issue);
        });

        updated.setSprintIssues(new HashSet<>());
        sprintRepository.save(updated);

        updated.setActive(FALSE);
        updated.setIsDone(TRUE);
        updated.setEndDate(snapshotDate);
        updated.setFinalSnapshotRecordedAt(snapshotDate);
        sprintRepository.save(updated);
    }

    private Pair<Boolean, String> validateSprintDatesForStart(Sprint sprint) {

        ZonedDateTime currentSystemDate = reduceTimeFromZonedDateTime(ZonedDateTime.now());
        Optional<ZonedDateTime> startSprintDate = ofNullable(sprint.getStartDate());
        boolean isSprintActive = sprint.getActive();

        if (isSprintActive) {
            return Pair.of(FALSE, SPRINT_ALREADY_STARTED);
        }

        if (startSprintDate.isEmpty()) {
            return Pair.of(TRUE, DATES_VALID);
        }

        ZonedDateTime startSprintDateReduced = reduceTimeFromZonedDateTime(startSprintDate.get());
        boolean isLaterThanCurrentSystemDate = startSprintDateReduced.isAfter(currentSystemDate);
        if (isLaterThanCurrentSystemDate) {
            return Pair.of(FALSE, SPRINT_START_DATE_IN_THE_FUTURE);
        }

        return Pair.of(TRUE, DATES_VALID);
    }
}
