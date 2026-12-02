package io.github.student.agile.analytics;

import io.github.student.agile.resource.analytics.SprintComparisonOrder;
import io.github.student.agile.resource.domain.Sprint;
import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests of {@link SprintComparisonOrder#OLDEST_FIRST}: startedAt, then startDate, then id, missing values last.
 */
class SprintComparisonOrderTest {

    private static final ZonedDateTime DAY_1 = ZonedDateTime.parse("2026-11-02T09:00:00Z");
    private static final ZonedDateTime DAY_2 = DAY_1.plusDays(1);
    private static final ZonedDateTime DAY_3 = DAY_1.plusDays(2);

    @Test
    void startedSprints_areOrderedByActualStart() {
        Sprint late = sprint(1, DAY_3, null);
        Sprint early = sprint(2, DAY_1, null);
        Sprint middle = sprint(3, DAY_2, null);

        assertThat(sorted(late, early, middle)).containsExactly(early, middle, late);
    }

    @Test
    void actualStart_winsOverPlannedStart() {
        // planned for a late day but started first
        Sprint startedFirst = sprint(1, DAY_1, DAY_3);
        Sprint startedSecond = sprint(2, DAY_2, DAY_1);

        assertThat(sorted(startedSecond, startedFirst)).containsExactly(startedFirst, startedSecond);
    }

    @Test
    void notStartedSprint_comesAfterStartedOnes_evenWhenPlannedEarlier() {
        Sprint notStarted = sprint(1, null, DAY_1);
        Sprint started = sprint(2, DAY_3, DAY_3);

        assertThat(sorted(notStarted, started)).containsExactly(started, notStarted);
    }

    @Test
    void equalActualStart_isResolvedByPlannedStart_withMissingPlannedStartLast() {
        Sprint plannedLater = sprint(1, DAY_1, DAY_2);
        Sprint plannedEarlier = sprint(2, DAY_1, DAY_1);
        Sprint notPlanned = sprint(3, DAY_1, null);

        assertThat(sorted(notPlanned, plannedLater, plannedEarlier))
                .containsExactly(plannedEarlier, plannedLater, notPlanned);
    }

    @Test
    void notStartedSprints_areOrderedByPlannedStart() {
        Sprint plannedLater = sprint(1, null, DAY_2);
        Sprint plannedEarlier = sprint(2, null, DAY_1);

        assertThat(sorted(plannedLater, plannedEarlier)).containsExactly(plannedEarlier, plannedLater);
    }

    @Test
    void equalDates_areResolvedById() {
        Sprint higherId = sprint(9, DAY_1, DAY_1);
        Sprint lowerId = sprint(4, DAY_1, DAY_1);

        assertThat(sorted(higherId, lowerId)).containsExactly(lowerId, higherId);
    }

    @Test
    void sprintsWithoutAnyDate_comeLast_orderedById() {
        Sprint noDatesHigherId = sprint(5, null, null);
        Sprint noDatesLowerId = sprint(1, null, null);
        Sprint onlyPlanned = sprint(7, null, DAY_3);
        Sprint started = sprint(8, DAY_3, null);

        assertThat(sorted(noDatesHigherId, onlyPlanned, noDatesLowerId, started))
                .containsExactly(started, onlyPlanned, noDatesLowerId, noDatesHigherId);
    }

    @Test
    void sameMomentInDifferentTimeZones_isEqual_soIdDecides() {
        // 10:00 in Warsaw (UTC+1 in November) is the same moment as 09:00 UTC
        Sprint warsaw = sprint(2, DAY_1.withZoneSameInstant(ZoneId.of("Europe/Warsaw")), null);
        Sprint utc = sprint(1, DAY_1, null);

        assertThat(sorted(warsaw, utc)).containsExactly(utc, warsaw);
    }

    @Test
    void order_doesNotDependOnInputOrder() {
        List<Sprint> expected = List.of(
                sprint(1, DAY_1, DAY_1),
                sprint(2, DAY_1, DAY_1),
                sprint(3, DAY_1, null),
                sprint(4, DAY_2, null),
                sprint(5, null, DAY_1),
                sprint(6, null, DAY_2),
                sprint(7, null, null),
                sprint(8, null, null));

        Random random = new Random(42);
        for (int attempt = 0; attempt < 20; attempt++) {
            List<Sprint> shuffled = new ArrayList<>(expected);
            Collections.shuffle(shuffled, random);

            assertThat(shuffled.stream().sorted(SprintComparisonOrder.OLDEST_FIRST).toList())
                    .containsExactlyElementsOf(expected);
        }
    }

    private static List<Sprint> sorted(Sprint... sprints) {
        return List.of(sprints).stream().sorted(SprintComparisonOrder.OLDEST_FIRST).toList();
    }

    private static Sprint sprint(Integer id, ZonedDateTime startedAt, ZonedDateTime startDate) {
        return Sprint.builder()
                .id(id)
                .name("Sprint " + id)
                .startedAt(startedAt)
                .startDate(startDate)
                .build();
    }
}
