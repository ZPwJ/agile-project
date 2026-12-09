package io.github.student.agile.builder;

import io.github.student.agile.resource.domain.Issue;
import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.SprintDTO;

import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.Set;

import static java.lang.Boolean.FALSE;
import static java.lang.Boolean.TRUE;

public class SprintBuilder {

    public static final String SPRINT_NAME = "Test sprint name";
    public static final String OTHER_SPRINT_NAME = "Other sprint name";
    public static final ZonedDateTime SPRINT_START_TIME = ZonedDateTime.now();
    public static final String SPRINT_GOAL = "Very important goal";
    public static final ZonedDateTime SPRINT_STARTED_AT = ZonedDateTime.parse("2026-01-01T09:00:00Z");
    public static final ZonedDateTime SPRINT_ENDED_AT = ZonedDateTime.parse("2026-01-14T17:00:00Z");

    public static SprintDTO createSprint(Integer projectID) {
        return SprintDTO.builder()
                .name(SPRINT_NAME)
                .startTime(SPRINT_START_TIME)
                .projectID(projectID)
                .build();
    }

    public static Sprint createSprintEntity(Project project, Boolean active) {
        return Sprint.builder()
                .name(SPRINT_NAME)
                .startDate(SPRINT_START_TIME)
                .isDone(FALSE)
                .sprintGoal(SPRINT_GOAL)
                .project(project)
                .sprintIssues(new HashSet<>())
                .active(active)
                .build();
    }

    public static Sprint createSprintEntityStartingAt(Project project, ZonedDateTime startDate) {
        Sprint sprint = createSprintEntity(project, FALSE);
        sprint.setStartDate(startDate);
        return sprint;
    }

    public static Sprint createSprintEntityWithPeriod(Project project, ZonedDateTime startDate, ZonedDateTime startedAt, ZonedDateTime endedAt) {
        Sprint sprint = createSprintEntityStartingAt(project, startDate);
        sprint.setStartedAt(startedAt);
        sprint.setEndedAt(endedAt);
        return sprint;
    }

    public static Sprint createSprintEntityWithIssues(Integer id, Set<Issue> issues) {
        Sprint sprint = createSprintEntity(null, FALSE);
        sprint.setId(id);
        sprint.setSprintIssues(issues);
        return sprint;
    }

    public static Sprint createFinishedSprintEntity(Project project) {
        Sprint sprint = createSprintEntity(project, FALSE);
        sprint.setIsDone(TRUE);
        sprint.setStartedAt(SPRINT_STARTED_AT);
        sprint.setEndedAt(SPRINT_ENDED_AT);
        return sprint;
    }
}
