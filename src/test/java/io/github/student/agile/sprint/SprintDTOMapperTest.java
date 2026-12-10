package io.github.student.agile.sprint;

import io.github.student.agile.project.Project;
import org.junit.jupiter.api.Test;

import java.time.ZonedDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SprintDTOMapperTest {

    @Test
    void mapsAllFieldsTest() {
        ZonedDateTime start = ZonedDateTime.parse("2026-12-01T09:00:00+01:00");
        ZonedDateTime end = start.plusDays(14);
        Sprint sprint = Sprint.builder().id(2).name("Sprint 1").startDate(start).endDate(end)
                .sprintGoal("Ship it").active(true).project(Project.builder().id(9).build()).build();

        SprintDTO dto = new SprintDTOMapper().map(sprint);

        assertEquals(new SprintDTO(2, "Sprint 1", start, end, true, "Ship it", 9), dto);
    }
}
