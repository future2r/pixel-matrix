package name.ulbricht.pixelmatrix.matrix;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MatrixTest {

    private static final Matrix COUNTING = Matrix.of(1, 2, 3, 4, 5, 6, 7, 8, 9);

    @Test
    void valuesAreStoredRowByRow() {
        assertEquals(3, COUNTING.size());
        assertEquals(1, COUNTING.radius());
        assertEquals(2, COUNTING.value(0, 1));
        assertEquals(4, COUNTING.value(1, 0));
        assertEquals(45, COUNTING.sum());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 8, 10, 16, 81})
    void otherNumbersOfValuesAreRejected(final int count) {
        final var values = new double[count];
        assertThrows(IllegalArgumentException.class, () -> Matrix.of(values));
    }

    @ParameterizedTest
    @ValueSource(doubles = {Double.NaN, Double.POSITIVE_INFINITY, 1e300})
    void valuesMustBeFiniteAsFloat(final double value) {
        assertThrows(IllegalArgumentException.class, () -> COUNTING.with(1, 1, value));
    }

    @Test
    void changingAValueLeavesTheOriginalUnchanged() {
        assertEquals(Matrix.of(1, 2, 3, 4, 5, 0, 7, 8, 9), COUNTING.with(1, 2, 0));
        assertEquals(6, COUNTING.value(1, 2));
    }

    @Test
    void theArraysAreCopies() {
        final var values = new double[9];
        final var matrix = Matrix.of(values);
        values[0] = 1;
        matrix.toArray()[1] = 1;
        assertEquals(Matrix.of(new double[9]), matrix);
    }

    @Test
    void positionsOutsideAreRejected() {
        assertThrows(IndexOutOfBoundsException.class, () -> COUNTING.value(0, 3));
        assertThrows(IndexOutOfBoundsException.class, () -> COUNTING.value(-1, 0));
    }

    @Test
    void growingAddsZerosAroundTheValues() {
        assertEquals(Matrix.of(
                0, 0, 0, 0, 0,
                0, 1, 2, 3, 0,
                0, 4, 5, 6, 0,
                0, 7, 8, 9, 0,
                0, 0, 0, 0, 0), COUNTING.resized(5));
    }

    @Test
    void shrinkingKeepsTheCenter() {
        assertEquals(COUNTING, COUNTING.resized(7).resized(3));
        assertEquals(Matrix.center(3), Matrix.center(7).resized(3));
        assertEquals(COUNTING, COUNTING.resized(3));
    }
}
