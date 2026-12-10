package io.github.student.agile.unit;

import io.github.student.agile.utils.collection.CollectionsUtils;
import org.apache.commons.lang3.tuple.Pair;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CollectionsUtilsTest {

    @Test
    void isNullOrEmptyReturnsTrueForNull() {
        assertTrue(CollectionsUtils.<String>isNullOrEmpty(null));
    }

    @Test
    void isNullOrEmptyReturnsTrueForEmptyCollection() {
        assertTrue(CollectionsUtils.isNullOrEmpty(List.of()));
    }

    @Test
    void isNullOrEmptyReturnsFalseForNonEmptyCollection() {
        assertFalse(CollectionsUtils.isNullOrEmpty(List.of(1)));
    }

    @Test
    void splitSetIntoTwoSubSetsDividesByPredicate() {
        Pair<Set<Integer>, Set<Integer>> result =
                CollectionsUtils.splitSetIntoTwoSubSets(List.of(1, 2, 3, 4, 5), number -> number % 2 == 0);

        assertEquals(Set.of(2, 4), result.getLeft());
        assertEquals(Set.of(1, 3, 5), result.getRight());
    }
}