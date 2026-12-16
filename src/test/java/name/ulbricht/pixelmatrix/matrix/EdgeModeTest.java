package name.ulbricht.pixelmatrix.matrix;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

class EdgeModeTest {

    @Test
    void repeat() {
        assertArrayEquals(new int[] {0, 0, 0, 0, 1, 2, 2, 2, 2}, resolve(EdgeMode.REPEAT, 3));
    }

    @Test
    void mirrorDoesNotRepeatTheEdge() {
        assertArrayEquals(new int[] {1, 2, 1, 0, 1, 2, 1, 0, 1}, resolve(EdgeMode.MIRROR, 3));
    }

    @Test
    void wrap() {
        assertArrayEquals(new int[] {0, 1, 2, 0, 1, 2, 0, 1, 2}, resolve(EdgeMode.WRAP, 3));
    }

    @Test
    void black() {
        assertArrayEquals(new int[] {-1, -1, -1, 0, 1, 2, -1, -1, -1}, resolve(EdgeMode.BLACK, 3));
    }

    @Test
    void aSinglePixelStandsForAllOthers() {
        final var zeros = new int[7];
        assertArrayEquals(zeros, resolve(EdgeMode.REPEAT, 1));
        assertArrayEquals(zeros, resolve(EdgeMode.MIRROR, 1));
        assertArrayEquals(zeros, resolve(EdgeMode.WRAP, 1));
    }

    /// Resolves all positions from 3 before to 3 behind the image.
    private static int[] resolve(final EdgeMode mode, final int length) {
        return IntStream.range(-3, length + 3).map(position -> mode.resolve(position, length)).toArray();
    }
}
