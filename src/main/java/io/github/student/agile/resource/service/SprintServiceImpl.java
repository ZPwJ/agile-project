package io.github.student.agile.resource.service;

import io.github.student.agile.exception.definition.NullIdentifierException;
import io.github.student.agile.resource.domain.BurndownPoint;
import io.github.student.agile.resource.domain.BurndownScope;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.SprintDTO;
import io.github.student.agile.resource.mapper.SprintDTOMapper;
import io.github.student.agile.resource.repository.BurndownPointRepository;
import io.github.student.agile.resource.repository.BurndownScopeRepository;
import io.github.student.agile.resource.repository.IssueRepository;
import io.github.student.agile.resource.repository.IssueStatusRepository;
import io.github.student.agile.resource.repository.ProjectRepository;
import io.github.student.agile.resource.repository.SprintRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.tuple.Pair;
import org.springframework.stereotype.Service;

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
    private final BurndownScopeRepository burndownScopeRepository;
    private final BurndownPointRepository burndownPointRepository;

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
                .endDate(sprintDTO.getEndTime())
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

        Sprint updated = lockSprint(sprintDTO.getId());
        Project project = updated.getProject();

        if (!updated.getName().equals(sprintDTO.getName())) {
            if (sprintRepository.existsByNameAndProject(sprintDTO.getName(), project)) {
                throw new RuntimeException(SPRINT_NAME_NOT_UNIQUE);
            }
        }

        updated.setName(sprintDTO.getName());
        updated.setSprintGoal(sprintDTO.getSprintGoal());
        updated.setStartDate(sprintDTO.getStartTime());
        updated.setEndDate(sprintDTO.getEndTime());

        sprintRepository.save(updated);
        return sprintDTOMapper.map(updated);
    }

    @Override
    public void deleteSprint(Integer sprintID) {

        Sprint sprintToBeDeleted = lockSprint(sprintID);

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

        if (!issueRepository.existsById(issueID)) {
            throw new RuntimeException(ISSUE_DOES_NOT_EXISTS);
        }
        Sprint sprint = lockSprint(sprintID);
        Issue issue = issueRepository.findById(issueID)
                .orElseThrow(() -> new RuntimeException(ISSUE_DOES_NOT_EXISTS));
        if (!isNull(issue.getSprint())) {
            throw new RuntimeException(ISSUE_ALREADY_HAS_SPRINT);
        }
        if (issue.getProjectID() != null && !sprint.getProject().getId().equals(issue.getProjectID())) {
            throw new IllegalArgumentException("Issue and sprint must belong to the same project");
        }
        if (issue.getProjectID() == null) {
            issue.setProjectID(sprint.getProject().getId());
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
    }

    @Override
    public void deleteIssueFromSprint(Integer sprintID, Integer issueID) {

        Sprint sprint = lockSprint(sprintID);
        Issue issue = issueRepository.findById(issueID)
                .orElseThrow(() -> new RuntimeException(ISSUE_DOES_NOT_EXISTS));

        if (issue.getSprint() == null || !sprintID.equals(issue.getSprint().getId())) {
            throw new IllegalArgumentException("Issue does not belong to this sprint");
        }

        Set<Issue> sprintIssues = sprint.getSprintIssues();
        sprintIssues.remove(issue);
        sprint.setSprintIssues(sprintIssues);
        sprintRepository.save(sprint);

        issue.setSprint(null);
        issueRepository.save(issue);
    }

    @Override
    public void startSprint(Integer sprintID) {

        Sprint updated = lockSprint(ofNullable(sprintID).orElseThrow(NullIdentifierException::new));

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

        List<BurndownScope> scope = new ArrayList<>();
        long total = 0;
        long completed = 0;
        boolean hasCompleted = false;
        for (Issue issue : updated.getSprintIssues()) {
            if (issue.getProjectID() == null) {
                issue.setProjectID(updated.getProject().getId());
            } else if (!issue.getProjectID().equals(updated.getProject().getId())) {
                throw new IllegalStateException("Issue and sprint must belong to the same project");
            }
            int estimation = ofNullable(issue.getEstimation()).orElse(0);
            if (estimation < 0) {
                throw new IllegalArgumentException("Issue estimation cannot be negative");
            }
            boolean done = issue.getIssueStatus() != null
                    && DONE.getStatusID().equals(issue.getIssueStatus().getId());
            scope.add(BurndownScope.builder().sprint(updated).issueId(issue.getId())
                    .estimation(estimation).doneAtStart(done).build());
            total = Math.addExact(total, estimation);
            if (done) {
                hasCompleted = true;
                completed = Math.addExact(completed, estimation);
            }
        }

        ZonedDateTime startedAt = ZonedDateTime.now();
        if (isNull(updated.getStartDate())) {
            updated.setStartDate(startedAt);
        }
        updated.setBurndownStartedAt(startedAt);

        if (isNull(updated.getInitialIssueCount())) {
            updated.setInitialIssueCount(issueRepository.countIssuesBySprint_Id(updated.getId()));
        }
        updated.setActive(TRUE);
        sprintRepository.save(updated);
        burndownScopeRepository.saveAll(scope);
        burndownPointRepository.save(BurndownPoint.builder().sprint(updated)
                .timestamp(startedAt).remaining(total).build());
        if (hasCompleted) {
            burndownPointRepository.save(BurndownPoint.builder().sprint(updated)
                    .timestamp(startedAt).remaining(total - completed).build());
        }
    }

    @Override
    public void stopSprint(Integer projectID) {

        Project project = projectRepository.lockById(projectID)
                .orElseThrow(() -> new RuntimeException(PROJECT_DOES_NOT_EXISTS));

        Sprint active = sprintRepository.findByActiveAndProject(TRUE, project)
                .orElseThrow(() -> new RuntimeException(NO_ACTIVE_SPRINT_IN_PROJECT));
        Sprint updated = sprintRepository.lockById(active.getId())
                .orElseThrow(() -> new RuntimeException(SPRINT_DOES_NOT_EXISTS));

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
        sprintRepository.save(updated);
        sprintRepository.deleteById(updated.getId());
    }

    private Sprint lockSprint(Integer sprintID) {
        Integer projectID = sprintRepository.findProjectIdById(sprintID)
                .orElseThrow(() -> new IllegalArgumentException(SPRINT_DOES_NOT_EXISTS));
        projectRepository.lockById(projectID)
                .orElseThrow(() -> new RuntimeException(PROJECT_DOES_NOT_EXISTS));
        return sprintRepository.lockById(sprintID)
                .orElseThrow(() -> new IllegalArgumentException(SPRINT_DOES_NOT_EXISTS));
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
