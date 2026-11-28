package io.github.student.agile.service;

import io.github.student.agile.resource.service.SprintMetrics;
import io.github.student.agile.resource.service.SprintMetricsService;
import io.github.student.agile.resource.service.SprintMetricsServiceImpl;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SprintMetricsServiceTest {

    private final SprintMetricsService service = new SprintMetricsServiceImpl(sprintIDs -> {
        throw new AssertionError("Snapshot calculation should not read events");
    });

    @Test
    void emptyScopeHasZeroMetrics() {
        assertEquals(new SprintMetrics(0, 0, 0, 0L, 0L),
                service.calculate(true, 0, Map.of(), Set.of()));
    }

    @Test
    void onlyUncompletedIssuesDoNotIncreaseVelocity() {
        assertEquals(new SprintMetrics(2, 0, 2, 0L, 8L),
                service.calculate(true, 2, Map.of(1, 3, 2, 5), Set.of()));
    }

    @Test
    void missingAndNegativeEstimationsCountAsIssuesWithZeroPoints() {
        Map<Integer, Integer> estimations = new HashMap<>();
        estimations.put(1, null);
        estimations.put(2, -3);
        estimations.put(3, null);
        estimations.put(4, -5);

        assertEquals(new SprintMetrics(4, 2, 2, 0L, 0L),
                service.calculate(true, 4, estimations, Set.of(1, 2)));
    }

    @Test
    void mixedScopeProducesTheSameMetricsRegardlessOfIterationOrder() {
        LinkedHashMap<Integer, Integer> estimations = new LinkedHashMap<>();
        estimations.put(1, 3);
        estimations.put(2, 5);
        estimations.put(3, null);
        estimations.put(4, 8);
        Set<Integer> completed = Set.of(1, 2, 3);
        SprintMetrics expected = new SprintMetrics(3, 3, 1, 8L, 8L);

        assertEquals(expected, service.calculate(true, 3, estimations, completed));
        assertEquals(expected, service.calculate(true, 3, estimations.reversed(), completed));
    }

    @Test
    void removedCompletedIssueDoesNotContributeToTheFinalScope() {
        assertEquals(new SprintMetrics(1, 0, 0, 0L, 0L),
                service.calculate(true, 1, Map.of(), Set.of(1)));
    }

    @Test
    void usesTheEstimationProvidedForTheLatestScopeEntry() {
        assertEquals(5L, service.calculate(true, 1, Map.of(1, 5), Set.of(1)).velocity());
        assertEquals(new SprintMetrics(1, 0, 1, 0L, 8L),
                service.calculate(true, 1, Map.of(1, 8), Set.of()));
        assertEquals(8L, service.calculate(true, 1, Map.of(1, 8), Set.of(1)).velocity());
    }

    @Test
    void unreliableHistoryReturnsNullMetricsEvenWhenPartialDataExists() {
        assertEquals(new SprintMetrics(null, null, null, null, null),
                service.calculate(false, null, Map.of(1, 5), Set.of(1)));
    }

    @Test
    void unreliableReportingScopePreservesTheKnownInitialCount() {
        assertEquals(new SprintMetrics(2, null, null, null, null),
                service.calculate(false, 2, Map.of(1, 5), Set.of(1)));
    }

    @Test
    void unknownInitialCountDoesNotHideKnownReportingMetrics() {
        assertEquals(new SprintMetrics(null, 1, 0, 5L, 0L),
                service.calculate(true, null, Map.of(1, 5), Set.of(1)));
    }

    @Test
    void separateCallsDoNotMixSprintState() {
        assertEquals(new SprintMetrics(1, 1, 0, 3L, 0L),
                service.calculate(true, 1, Map.of(1, 3), Set.of(1)));
        assertEquals(new SprintMetrics(1, 0, 1, 0L, 8L),
                service.calculate(true, 1, Map.of(1, 8), Set.of()));
    }

    @Test
    void pointTotalsCanExceedIntegerRange() {
        Map<Integer, Integer> estimations = Map.of(
                1, Integer.MAX_VALUE, 2, Integer.MAX_VALUE,
                3, Integer.MAX_VALUE, 4, Integer.MAX_VALUE);
        long total = 2L * Integer.MAX_VALUE;

        assertEquals(new SprintMetrics(4, 2, 2, total, total),
                service.calculate(true, 4, estimations, Set.of(1, 2)));
    }
}
