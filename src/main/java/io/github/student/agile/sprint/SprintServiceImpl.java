package io.github.student.agile.sprint;

import io.github.student.agile.common.CollectionsUtils;
import io.github.student.agile.common.DateUtils;
import io.github.student.agile.common.exception.BusinessRuleException;
import io.github.student.agile.common.exception.NullIdentifierException;
import io.github.student.agile.common.exception.ResourceNotFoundException;
import io.github.student.agile.dictionary.IssueStatusRepository;
import io.github.student.agile.issue.AuditRevisionEntity;
import io.github.student.agile.issue.Issue;
import io.github.student.agile.issue.IssueRepository;
import io.github.student.agile.project.Project;
import io.github.student.agile.project.ProjectRepository;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.tuple.Pair;
import org.hibernate.envers.AuditReaderFactory;
import org.springframework.stereotype.Service;

import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static io.github.student.agile.common.exception.ExceptionMessages.ACTIVE_SPRINT_EXISTS;
import static io.github.student.agile.common.exception.ExceptionMessages.EMPTY_SPRINT;
import static io.github.student.agile.common.exception.ExceptionMessages.ISSUE_ALREADY_HAS_SPRINT;
import static io.github.student.agile.common.exception.ExceptionMessages.ISSUE_DOES_NOT_EXISTS;
import static io.github.student.agile.common.exception.ExceptionMessages.NO_ACTIVE_SPRINT_IN_PROJECT;
import static io.github.student.agile.common.exception.ExceptionMessages.PROJECT_DOES_NOT_EXISTS;
import static io.github.student.agile.common.exception.ExceptionMessages.SPRINT_ALREADY_STARTED;
import static io.github.student.agile.common.exception.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.common.exception.ExceptionMessages.SPRINT_END_DATE_BEFORE_START_DATE;
import static io.github.student.agile.common.exception.ExceptionMessages.SPRINT_NAME_NOT_UNIQUE;
import static io.github.student.agile.common.exception.ExceptionMessages.SPRINT_START_DATE_IN_THE_FUTURE;
import static io.github.student.agile.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.dictionary.IssueStatusID.TO_DO;
import static java.lang.Boolean.FALSE;
import static java.lang.Boolean.TRUE;
import static java.util.Objects.isNull;
import static java.util.Optional.ofNullable;

@Service
@Transactional
@RequiredArgsConstructor
class SprintServiceImpl implements SprintService {

    private static final String DATES_VALID = "Dates are valid";

    private final SprintRepository sprintRepository;
    private final IssueRepository issueRepository;
    private final ProjectRepository projectRepository;
    private final IssueStatusRepository issueStatusRepository;
    private final SprintDTOMapper sprintDTOMapper;
    private final EntityManager entityManager;

    @Override
    public SprintDTO getActiveSprint(Integer projectID) {

        Project project = projectRepository.findById(projectID)
                .orElseThrow(() -> new ResourceNotFoundException(PROJECT_DOES_NOT_EXISTS));

        if (sprintRepository.findByActiveAndProject(TRUE, project).isPresent()) {
            return sprintDTOMapper.map(sprintRepository.findByActiveAndProject(TRUE, project).get());
        }
        return null;
    }

    @Override
    public List<SprintDTO> getAllNonActivatedSprints(Integer projectID) {

        Project project = projectRepository.findById(projectID)
                .orElseThrow(() -> new ResourceNotFoundException(PROJECT_DOES_NOT_EXISTS));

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
                .orElseThrow(() -> new ResourceNotFoundException(PROJECT_DOES_NOT_EXISTS));

        if (sprintRepository.existsByNameAndProject(sprintDTO.getName(), project)) {
            throw new BusinessRuleException(SPRINT_NAME_NOT_UNIQUE);
        }

        validateSprintDatesOrder(sprintDTO.getStartTime(), sprintDTO.getEndTime());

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

        Project project = projectRepository.findById(sprintDTO.getProjectID())
                .orElseThrow(() -> new ResourceNotFoundException(PROJECT_DOES_NOT_EXISTS));

        Sprint updated = sprintRepository.findById(sprintDTO.getId())
                .orElseThrow(() -> new ResourceNotFoundException(SPRINT_DOES_NOT_EXISTS));

        if (!updated.getName().equals(sprintDTO.getName())) {
            if (sprintRepository.existsByNameAndProject(sprintDTO.getName(), project)) {
                throw new BusinessRuleException(SPRINT_NAME_NOT_UNIQUE);
            }
        }

        validateSprintDatesOrder(sprintDTO.getStartTime(), sprintDTO.getEndTime());

        updated.setName(sprintDTO.getName());
        updated.setSprintGoal(sprintDTO.getSprintGoal());
        updated.setStartDate(sprintDTO.getStartTime());
        updated.setEndDate(sprintDTO.getEndTime());

        sprintRepository.save(updated);
        return sprintDTOMapper.map(updated);
    }

    @Override
    public void deleteSprint(Integer sprintID) {

        Sprint sprintToBeDeleted = sprintRepository.findById(sprintID)
                .orElseThrow(() -> new ResourceNotFoundException(SPRINT_DOES_NOT_EXISTS));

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
                .orElseThrow(() -> new ResourceNotFoundException(ISSUE_DOES_NOT_EXISTS));
        Sprint sprint = sprintRepository.findById(sprintID)
                .orElseThrow(() -> new ResourceNotFoundException(SPRINT_DOES_NOT_EXISTS));
        if (!isNull(issue.getSprint())) {
            throw new BusinessRuleException(ISSUE_ALREADY_HAS_SPRINT);
        }
        Integer sprintProjectId = sprint.getProject() != null ? sprint.getProject().getId() : null;
        if (issue.getProjectID() != null && !Objects.equals(issue.getProjectID(), sprintProjectId)) {
            throw new BusinessRuleException("Issue does not belong to the sprint's project");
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

        Sprint sprint = sprintRepository.findById(sprintID)
                .orElseThrow(() -> new ResourceNotFoundException(SPRINT_DOES_NOT_EXISTS));
        Issue issue = issueRepository.findById(issueID)
                .orElseThrow(() -> new ResourceNotFoundException(ISSUE_DOES_NOT_EXISTS));

        Set<Issue> sprintIssues = sprint.getSprintIssues();
        sprintIssues.remove(issue);
        sprint.setSprintIssues(sprintIssues);
        sprintRepository.save(sprint);

        issue.setSprint(null);
        issueRepository.save(issue);
    }

    @Override
    public void startSprint(Integer sprintID) {

        Sprint updated = sprintRepository.findById(ofNullable(sprintID).orElseThrow(NullIdentifierException::new))
                .orElseThrow(() -> new ResourceNotFoundException(SPRINT_DOES_NOT_EXISTS));

        if (sprintRepository.findByActiveAndProject(TRUE, updated.getProject()).isPresent()) {
            throw new RuntimeException(ACTIVE_SPRINT_EXISTS);
        }

        if (updated.getSprintIssues().isEmpty()) {
            throw new BusinessRuleException(EMPTY_SPRINT);
        }

        Pair<Boolean, String> validationResult = validateSprintDatesForStart(updated);
        if (!validationResult.getKey()) {
            throw new BusinessRuleException(validationResult.getValue());
        }

        if (isNull(updated.getStartDate())) {
            updated.setStartDate(AuditRevisionEntity.nextTimestamp());
        }

        validateSprintDatesOrder(updated.getStartDate(), updated.getEndDate());

        updated.setActive(TRUE);
        sprintRepository.save(updated);
    }

    @Override
    public void stopSprint(Integer projectID) {

        Project project = projectRepository.findById(projectID)
                .orElseThrow(() -> new ResourceNotFoundException(PROJECT_DOES_NOT_EXISTS));

        Sprint updated = sprintRepository.findByActiveAndProject(TRUE, project)
                .orElseThrow(() -> new BusinessRuleException(NO_ACTIVE_SPRINT_IN_PROJECT));

        Pair<Set<Issue>, Set<Issue>> dividedSet = CollectionsUtils.splitSetIntoTwoSubSets(
                updated.getSprintIssues(),
                issue -> issue.getIssueStatus().getId().equals(DONE.getStatusID()));
        Set<Issue> doneIssues = dividedSet.getKey();
        Set<Issue> uncompletedIssues = dividedSet.getValue();

        AuditRevisionEntity rev = AuditReaderFactory.get(entityManager)
                .getCurrentRevision(AuditRevisionEntity.class, true);
        ZonedDateTime closedAt = rev.getChangedAt();

        uncompletedIssues.forEach(issue -> {
            issue.setSprint(null);
            issue.setIssueStatus(issueStatusRepository.findById(TO_DO.getStatusID()).orElseThrow());
            issueRepository.save(issue);
        });

        updated.setSprintIssues(new HashSet<>(doneIssues));
        updated.setActive(FALSE);
        updated.setIsDone(TRUE);
        updated.setClosedAt(closedAt);
        if (isNull(updated.getEndDate())) {
            updated.setEndDate(closedAt);
        }
        sprintRepository.save(updated);
    }

    private void validateSprintDatesOrder(ZonedDateTime startDate, ZonedDateTime endDate) {
        if (!isNull(startDate) && !isNull(endDate) && endDate.isBefore(startDate)) {
            throw new IllegalArgumentException(SPRINT_END_DATE_BEFORE_START_DATE);
        }
    }

    private Pair<Boolean, String> validateSprintDatesForStart(Sprint sprint) {

        ZonedDateTime currentSystemDate = DateUtils.reduceTimeFromZonedDateTime(ZonedDateTime.now());
        Optional<ZonedDateTime> startSprintDate = ofNullable(sprint.getStartDate());
        boolean isSprintActive = sprint.getActive();

        if (isSprintActive) {
            return Pair.of(FALSE, SPRINT_ALREADY_STARTED);
        }

        if (startSprintDate.isEmpty()) {
            return Pair.of(TRUE, DATES_VALID);
        }

        ZonedDateTime startSprintDateReduced = DateUtils.reduceTimeFromZonedDateTime(startSprintDate.get());
        boolean isLaterThanCurrentSystemDate = startSprintDateReduced.isAfter(currentSystemDate);
        if (isLaterThanCurrentSystemDate) {
            return Pair.of(FALSE, SPRINT_START_DATE_IN_THE_FUTURE);
        }

        return Pair.of(TRUE, DATES_VALID);
    }
}