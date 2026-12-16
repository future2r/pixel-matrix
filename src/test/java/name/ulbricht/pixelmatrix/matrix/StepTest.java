package name.ulbricht.pixelmatrix.matrix;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class StepTest {

    private static final Matrix CENTER = Matrix.center(3);

    @Test
    void theAutomaticDivisorIsTheSum() {
        assertEquals(16, Divisor.AUTOMATIC.valueFor(Matrix.of(1, 2, 1, 2, 4, 2, 1, 2, 1)));
        assertEquals(-1, Divisor.AUTOMATIC.valueFor(Matrix.of(0, 0, 0, 0, -1, 0, 0, 0, 0)));
    }

    @Test
    void theAutomaticDivisorIsOneIfTheSumIsZero() {
        assertEquals(1, Divisor.AUTOMATIC.valueFor(Matrix.of(0, -1, 0, -1, 4, -1, 0, -1, 0)));
        assertEquals(1, Divisor.AUTOMATIC.valueFor(Matrix.of(0.1, 0.2, -0.3, 0, 0, 0, 0, 0, 0)));
    }

    @Test
    void aFixedDivisorIgnoresTheMatrix() {
        assertEquals(3, Divisor.of(3).valueFor(CENTER));
    }

    @ParameterizedTest
    @ValueSource(doubles = {0, 1e-300, Double.NaN, Double.POSITIVE_INFINITY})
    void unusableDivisorsAreRejected(final double divisor) {
        assertThrows(IllegalArgumentException.class, () -> Divisor.of(divisor));
        assertThrows(IllegalArgumentException.class,
                () -> new Gradient(CENTER, CENTER, divisor, EdgeMode.REPEAT, 1, true));
    }

    @ParameterizedTest
    @ValueSource(doubles = {-0.1, 1.1, Double.NaN})
    void theStrengthIsLimited(final double strength) {
        assertThrows(IllegalArgumentException.class,
                () -> new Convolution(CENTER, Divisor.AUTOMATIC, 0, EdgeMode.REPEAT, strength, true));
        assertThrows(IllegalArgumentException.class,
                () -> new Gradient(CENTER, CENTER, 1, EdgeMode.REPEAT, strength, true));
        assertThrows(IllegalArgumentException.class, () -> new ColorTransform(CENTER, 0, 0, 0, strength, true));
    }

    @Test
    void matricesMustFitTheStep() {
        final var large = Matrix.center(5);
        assertThrows(IllegalArgumentException.class, () -> new Gradient(CENTER, large));
        assertThrows(IllegalArgumentException.class, () -> new ColorTransform(large, 0, 0, 0));
    }

    @Test
    void aChainCopiesItsSteps() {
        final var steps = new ArrayList<Step>(List.of(new Convolution(CENTER)));
        final var chain = new Chain(steps);
        steps.clear();
        assertEquals(1, chain.steps().size());
    }
}
