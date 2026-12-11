package io.github.student.agile.analytics.service;

import io.github.student.agile.exception.definition.NotFoundException;
import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.domain.SprintBacklogHistory;
import io.github.student.agile.analytics.dto.SingleSprintReportDTO;
import io.github.student.agile.resource.repository.SprintRepository;
import io.github.student.agile.resource.service.SprintHistoryService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.tuple.Pair;
import org.springframework.stereotype.Service;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.Set;

import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_DOES_NOT_EXISTS;
import static io.github.student.agile.exception.dictionary.ExceptionMessages.SPRINT_NOT_STARTED;
import static io.github.student.agile.resource.domain.dictionary.IssueStatusID.DONE;
import static io.github.student.agile.resource.domain.dictionary.ReportStatus.ACTIVE_MSG;
import static io.github.student.agile.resource.domain.dictionary.ReportStatus.DONE_MSG;
import static io.github.student.agile.utils.collection.CollectionsUtils.splitSetIntoTwoSubSets;
import static java.util.Objects.isNull;

@Service
@Transactional
@RequiredArgsConstructor
public class SingleReportServiceImpl implements SingleReportService {
    private final SprintRepository sprintRepository;
    private final SprintHistoryService historyHelper;

    @Override
    public SingleSprintReportDTO generateReport(Integer sprintId) {
        Sprint sprint = sprintRepository.findById(sprintId).orElseThrow(() -> new NotFoundException(SPRINT_DOES_NOT_EXISTS));
        return generateReport(sprint);
    }
    private SingleSprintReportDTO generateReport(Sprint sprint){
        if(!sprint.getIsDone() && !sprint.getActive()) throw new RuntimeException(SPRINT_NOT_STARTED);
        ZonedDateTime reportTime = isNull(sprint.getEndDate()) ? ZonedDateTime.now():sprint.getEndDate().minusNanos(1000);
        SingleSprintReportDTO.SingleSprintReportDTOBuilder builder = SingleSprintReportDTO.builder();
        builder.sprintId(sprint.getId()).projectId(sprint.getProject().getId()).name(sprint.getName())
                .startTime(sprint.getStartDate()).endTime(sprint.getEndDate())
                .sprintStatusDesc(sprint.getIsDone() ? DONE_MSG:ACTIVE_MSG);
        List<Issue> issuesAtStart = historyHelper.getIssuesForSprint(sprint.getId(),sprint.getStartDate()).stream().map(SprintBacklogHistory::getIssue).toList();
        builder.issuesAtStart(issuesAtStart.size());
        List<Issue> issuesAtEnd = historyHelper.getIssuesForSprint(sprint.getId(),reportTime).stream().map(SprintBacklogHistory::getIssue).toList();
        builder.currentIssues(issuesAtEnd.size());
        Pair<Set<Issue>, Set<Issue>> dividedSet = splitSetIntoTwoSubSets(issuesAtEnd,
                issue->issue.getIssueStatus().getId().equals(DONE.getStatusID()) && !reportTime.isBefore(issue.getDoneDate()));
        Set<Issue> done = dividedSet.getKey(), notDone = dividedSet.getValue();
        builder.finishedIssues(done.size()).unfinishedIssues(notDone.size())
                .velocity(sumEstimations(done)).unfinishedEstimation(sumEstimations(notDone));
        return builder.build();
    }
    private int sumEstimations(Set<Issue> issues){
        return issues.stream().filter(i->!isNull(i.getEstimation())).mapToInt(Issue::getEstimation).sum();
    }
}
