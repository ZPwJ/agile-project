package io.github.student.agile.resource.service;

import io.github.student.agile.exception.definition.FinishedSprintModificationException;
import io.github.student.agile.exception.definition.IssueNotFoundException;
import io.github.student.agile.exception.definition.IssueNotInSprintException;
import io.github.student.agile.exception.definition.NullIdentifierException;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.SprintDTO;
import io.github.student.agile.resource.mapper.SprintDTOMapper;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.SprintRepository;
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
import static io.github.student.agile.exception.dictionary.ExceptionMessages.NO_ACTIVE_SPRINT_IN_PROJECT;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_ALREADY_STARTED;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_NAME_NOT_UNIQUE;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_START_DATE_IN_THE_FUTURE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.TO_DO;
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
    private final ProjectAccessService projectAccessService;
    private final IssueStatusRepository issueStatusRepository;
    private final SprintDTOMapper sprintDTOMapper;
    private final SprintEventRecorder sprintEventRecorder;
    private final Clock clock;

    @Override
    public SprintDTO getActiveSprint(Integer projectID) {

        Project project = projectAccessService.findAccessibleProject(projectID);

        if (sprintRepository.findByActiveAndProject(TRUE, project).isPresent()) {
            return sprintDTOMapper.map(sprintRepository.findByActiveAndProject(TRUE, project).get());
        }
        return null;
    }

    @Override
    public List<SprintDTO> getAllNonActivatedSprints(Integer projectID) {

        Project project = projectAccessService.findAccessibleProject(projectID);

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

        Project project = projectAccessService.findAccessibleProject(sprintDTO.getProjectID());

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

        Project project = projectAccessService.findAccessibleProject(sprintDTO.getProjectID());

        Sprint updated = projectAccessService.findAccessibleSprint(sprintDTO.getId());
        ensureNotFinished(updated);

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

        Sprint sprintToBeDeleted = projectAccessService.findAccessibleSprint(sprintID);
        ensureNotFinished(sprintToBeDeleted);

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

        Issue existingIssue = issueRepository.findById(issueID)
                .orElseThrow(IssueNotFoundException::new);
        Sprint sprint = projectAccessService.findAccessibleSprint(sprintID);
        Issue issue = ensureInProjectOf(sprint, existingIssue);
        ensureNotFinished(sprint);
        if (!isNull(issue.getSprint())) {
            throw new RuntimeException(ISSUE_ALREADY_HAS_SPRINT);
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
        sprintEventRecorder.recordAdded(issue);
    }

    @Override
    public void deleteIssueFromSprint(Integer sprintID, Integer issueID) {

        Sprint sprint = projectAccessService.findAccessibleSprint(sprintID);
        ensureNotFinished(sprint);
        Issue issue = issueRepository.findById(issueID)
                .map(existingIssue -> ensureInProjectOf(sprint, existingIssue))
                .orElseThrow(IssueNotFoundException::new);
        ensureBelongsTo(sprint, issue);
        sprintEventRecorder.recordRemoved(issue);

        Set<Issue> sprintIssues = sprint.getSprintIssues();
        sprintIssues.remove(issue);
        sprint.setSprintIssues(sprintIssues);
        sprintRepository.save(sprint);

        issue.setSprint(null);
        issueRepository.save(issue);
    }

    @Override
    public void startSprint(Integer sprintID) {

        Sprint updated = projectAccessService.findAccessibleSprint(ofNullable(sprintID).orElseThrow(NullIdentifierException::new));
        ensureNotFinished(updated);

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

        updated.setStartedAt(ZonedDateTime.now(clock));
        updated.setActive(TRUE);
        sprintRepository.save(updated);
        sprintEventRecorder.recordScopeAtStart(updated);
    }

    @Override
    public void stopSprint(Integer projectID) {

        Project project = projectAccessService.findAccessibleProject(projectID);

        Sprint updated = sprintRepository.findByActiveAndProject(TRUE, project)
                .orElseThrow(() -> new RuntimeException(NO_ACTIVE_SPRINT_IN_PROJECT));

        Pair<Set<Issue>, Set<Issue>> dividedSet = splitSetIntoTwoSubSets(updated.getSprintIssues(), issue -> issue.getIssueStatus().getId().equals(DONE.getStatusID()));
        Set<Issue> doneIssues = dividedSet.getKey();
        Set<Issue> uncompletedIssues = dividedSet.getValue();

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
        updated.setEndedAt(ZonedDateTime.now(clock));
        sprintRepository.save(updated);
    }

    private static Issue ensureInProjectOf(Sprint sprint, Issue issue) {
        if (!sprint.getProject().getId().equals(issue.getProjectID())) {
            throw new IssueNotFoundException();
        }
        return issue;
    }

    private static void ensureNotFinished(Sprint sprint) {
        if (sprint.isFinished()) {
            throw new FinishedSprintModificationException();
        }
    }

    private static void ensureBelongsTo(Sprint sprint, Issue issue) {
        boolean belongsToSprint = Optional.ofNullable(issue.getSprint())
                .map(Sprint::getId)
                .filter(sprint.getId()::equals)
                .isPresent();
        if (!belongsToSprint) {
            throw new IssueNotInSprintException();
        }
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
