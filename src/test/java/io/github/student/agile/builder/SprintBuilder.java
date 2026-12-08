package io.github.student.agile.builder;

import io.github.student.agile.resource.domain.Project;
import io.github.student.agile.resource.domain.Sprint;
import io.github.student.agile.resource.dto.SprintDTO;

import java.time.ZonedDateTime;
import java.util.HashSet;

import static java.lang.Boolean.FALSE;
import static java.lang.Boolean.TRUE;

public class SprintBuilder {

    public static final String SPRINT_NAME = "Test sprint name";
    public static final ZonedDateTime SPRINT_START_TIME = ZonedDateTime.now();
    public static final String SPRINT_GOAL = "Very important goal";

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

    public static Sprint createSprintEntity(Project project, String name, Boolean active) {
        Sprint sprint = createSprintEntity(project, active);
        sprint.setName(name);
        return sprint;
    }

    /** A sprint in the state left by {@code stopSprint}: not active, done, with an end date and no issues. */
    public static Sprint createFinishedSprintEntity(Project project) {
        Sprint sprint = createSprintEntity(project, FALSE);
        sprint.setIsDone(TRUE);
        sprint.setStartedAt(SPRINT_START_TIME);
        sprint.setEndDate(SPRINT_START_TIME.plusDays(14));
        return sprint;
    }
}
