package io.github.student.agile.issue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.ValueInstantiationException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EstimationTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void shouldCreateValidEstimation() {
        Estimation estimation = new Estimation(5, EstimationUnit.STORY_POINTS);

        assertEquals(5, estimation.value());
        assertEquals(EstimationUnit.STORY_POINTS, estimation.unit());
    }

    @Test
    void shouldAllowZeroEstimation() {
        Estimation estimation = Estimation.zero(EstimationUnit.HOURS);

        assertEquals(0, estimation.value());
        assertEquals(EstimationUnit.HOURS, estimation.unit());
    }

    @Test
    void shouldRejectNullValue() {
        assertThrows(IllegalArgumentException.class,
                () -> new Estimation(null, EstimationUnit.STORY_POINTS));
    }

    @Test
    void shouldRejectMissingValueInJson() {
        String jsonWithoutValue = "{\"unit\":\"STORY_POINTS\"}";

        assertThrows(ValueInstantiationException.class,
                () -> objectMapper.readValue(jsonWithoutValue, Estimation.class));
    }

    @Test
    void shouldRejectNegativeValue() {
        assertThrows(IllegalArgumentException.class,
                () -> new Estimation(-1, EstimationUnit.STORY_POINTS));
    }

    @Test
    void shouldRejectNullUnit() {
        assertThrows(IllegalArgumentException.class,
                () -> new Estimation(5, null));
    }

    @Test
    void shouldAddEstimationsWithSameUnit() {
        Estimation first = Estimation.of(3, EstimationUnit.STORY_POINTS);
        Estimation second = Estimation.of(5, EstimationUnit.STORY_POINTS);

        Estimation result = first.plus(second);

        assertEquals(8, result.value());
        assertEquals(EstimationUnit.STORY_POINTS, result.unit());
    }

    @Test
    void shouldRejectAddingDifferentUnits() {
        Estimation points = Estimation.of(3, EstimationUnit.STORY_POINTS);
        Estimation hours = Estimation.of(4, EstimationUnit.HOURS);

        assertThrows(IllegalArgumentException.class, () -> points.plus(hours));
    }

    @Test
    void shouldRejectAddingNullEstimation() {
        Estimation points = Estimation.of(3, EstimationUnit.STORY_POINTS);

        assertThrows(IllegalArgumentException.class, () -> points.plus(null));
    }
}