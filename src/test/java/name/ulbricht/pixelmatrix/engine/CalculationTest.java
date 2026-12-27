package name.ulbricht.pixelmatrix.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import name.ulbricht.pixelmatrix.matrix.Chain;
import name.ulbricht.pixelmatrix.matrix.ColorTransform;
import name.ulbricht.pixelmatrix.matrix.Convolution;
import name.ulbricht.pixelmatrix.matrix.Divisor;
import name.ulbricht.pixelmatrix.matrix.EdgeMode;
import name.ulbricht.pixelmatrix.matrix.Gradient;
import name.ulbricht.pixelmatrix.matrix.Matrix;
import name.ulbricht.pixelmatrix.matrix.Step;

class CalculationTest {

    private static final PixelImage SOURCE = PixelImage.wrap(23, 17, new Random(1).ints(23 * 17).toArray());
    private static final Step BLUR = new Convolution(Matrix.of(1, 2, 1, 2, 4, 2, 1, 2, 1));
    private static final Step INVERT =
            new ColorTransform(Matrix.of(-1, 0, 0, 0, -1, 0, 0, 0, -1), 255, 255, 255, 0.7, true);
    private static final Step SOBEL =
            new Gradient(Matrix.of(-1, 0, 1, -2, 0, 2, -1, 0, 1), Matrix.of(-1, -2, -1, 0, 0, 0, 1, 2, 1));
    private static final JavaEngine ENGINE = new JavaEngine();

    @Test
    void withoutStepsTheResultIsTheSource() {
        final var calculation = run(Chain.EMPTY, -1, null);
        assertSame(SOURCE, calculation.input());
        assertSame(SOURCE, calculation.output());
        // and a step can follow it
        check(new Chain(BLUR), 0, calculation);
    }

    @Test
    void everyFollowingCalculationIsCorrect() {
        final var chains = List.of(Chain.EMPTY, new Chain(BLUR), new Chain(BLUR, INVERT),
                new Chain(BLUR, INVERT, SOBEL),
                new Chain(BLUR, INVERT.withEnabled(false), SOBEL), new Chain(SOBEL, INVERT, BLUR),
                new Chain(BLUR, INVERT, BLUR));
        final var states = chains.stream().flatMap(CalculationTest::selections).toList();
        for (final var first : states) {
            final var previous = run(first.chain(), first.selected(), null);
            for (final var second : states) {
                check(second.chain(), second.selected(), previous);
            }
        }
    }

    @Test
    void selectingAnotherStepKeepsTheResult() {
        final var first = run(new Chain(BLUR, INVERT, SOBEL), 2, null);
        final var second = run(new Chain(BLUR, INVERT, SOBEL), 1, first);
        assertSame(first.output(), second.output());
        assertEquals(first.time(), second.time());
        assertEquals(ENGINE.apply(BLUR, SOURCE), second.input());
    }

    @Test
    void theStepsAboveTheSelectedOneAreNotRepeated() {
        final var first = run(new Chain(BLUR, INVERT), 1, null);
        final var second = run(new Chain(BLUR, SOBEL), 1, first);
        assertSame(first.input(), second.input());
    }

    @ParameterizedTest
    @EnumSource
    void theTraceShowsTheResultOfTheEngine(final EdgeMode edge) {
        final var steps = List.of(BLUR, SOBEL, INVERT,
                new Convolution(Matrix.of(0.3, -1, 0.1, 1 / 9.0, 2, 0, -0.7, 0.2, 5), Divisor.of(3), 20, edge, 0.3,
                        true),
                new Convolution(Matrix.of(IntStream.range(0, 49).mapToDouble(i -> i % 5 - 1).toArray()),
                        Divisor.AUTOMATIC, -3, edge, 1, true),
                new Gradient(Matrix.center(5), Matrix.center(5), 1.7, edge, 0.5, true));
        for (final var step : steps) {
            final var result = ENGINE.apply(step, SOURCE);
            for (var y = 0; y < SOURCE.height(); y++) {
                for (var x = 0; x < SOURCE.width(); x++) {
                    for (var channel = 0; channel < 3; channel++) {
                        assertEquals(result.argb(x, y) >> 16 - 8 * channel & 0xFF,
                                PixelTrace.of(step, SOURCE, x, y, channel).result());
                    }
                }
            }
        }
    }

    /// A chain with each of its steps selected; in an empty chain, no step is selected.
    private static Stream<Selection> selections(final Chain chain) {
        final var first = chain.steps().isEmpty() ? -1 : 0;
        return IntStream.range(first, chain.steps().size()).mapToObj(selected -> new Selection(chain, selected));
    }

    private static void check(final Chain chain, final int selected, final Calculation previous) {
        final var calculation = run(chain, selected, previous);
        assertEquals(ENGINE.apply(chain, SOURCE), calculation.output());
        assertEquals(ENGINE.apply(new Chain(chain.steps().subList(0, Math.max(0, selected))), SOURCE),
                calculation.input());
    }

    private static Calculation run(final Chain chain, final int selected, final Calculation previous) {
        return Calculation.run(SOURCE, chain, selected, EngineType.JAVA, previous);
    }

    private record Selection(Chain chain, int selected) {
    }
}
