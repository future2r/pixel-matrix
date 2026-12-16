package name.ulbricht.pixelmatrix.matrix;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ChainTest {

    private static final Step A = new Convolution(Matrix.center(3));
    private static final Step B = new Convolution(Matrix.center(5));
    private static final Step C = new Gradient(Matrix.center(3), Matrix.center(3));

    @Test
    void changesReturnANewChain() {
        final var chain = new Chain(A, B);
        assertEquals(new Chain(A, C), chain.with(1, C));
        assertEquals(new Chain(A, C, B), chain.inserted(1, C));
        assertEquals(new Chain(A, B, C), chain.inserted(2, C));
        assertEquals(new Chain(B), chain.removed(0));
        assertEquals(new Chain(A, B), chain);
    }

    @Test
    void moving() {
        assertEquals(new Chain(B, C, A), new Chain(A, B, C).moved(0, 2));
        assertEquals(new Chain(C, A, B), new Chain(A, B, C).moved(2, 0));
    }

    @Test
    void strengthAndSwitchChangeNothingElse() {
        final var color = new ColorTransform(Matrix.center(3), 1, 2, 3);
        assertEquals(new ColorTransform(Matrix.center(3), 1, 2, 3, 0.5, true), color.withStrength(0.5));
        assertEquals(new ColorTransform(Matrix.center(3), 1, 2, 3, 1, false), color.withEnabled(false));
        final var gradient = new Gradient(Matrix.center(3), Matrix.center(3), 4, EdgeMode.WRAP, 0.2, true);
        assertEquals(new Gradient(Matrix.center(3), Matrix.center(3), 4, EdgeMode.WRAP, 0.5, false),
                gradient.withStrength(0.5).withEnabled(false));
        final var convolution = new Convolution(Matrix.center(3), Divisor.of(4), 5, EdgeMode.WRAP, 0.2, true);
        assertEquals(new Convolution(Matrix.center(3), Divisor.of(4), 5, EdgeMode.WRAP, 0.5, false),
                convolution.withStrength(0.5).withEnabled(false));
    }
}
