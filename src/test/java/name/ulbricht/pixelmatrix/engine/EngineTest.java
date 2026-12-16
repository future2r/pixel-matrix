package name.ulbricht.pixelmatrix.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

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

class EngineTest {

    private static final Matrix ONES = Matrix.of(1, 1, 1, 1, 1, 1, 1, 1, 1);
    private static final Matrix INVERT = Matrix.of(-1, 0, 0, 0, -1, 0, 0, 0, -1);

    /// Smaller than the matrices, narrower than a vector, with and without a rest, and with several bands.
    private static final int[][] SIZES = {{1, 1}, {2, 3}, {3, 2}, {1, 40}, {16, 5}, {37, 50}, {67, 1500}};

    @Test
    void bothEnginesAreAvailable() {
        assertTrue(EngineType.VECTOR.isAvailable());
        assertEquals(EngineType.VECTOR, EngineType.preferred());
    }

    @ParameterizedTest
    @EnumSource
    void theMeanOfNineGrayPixels(final EngineType type) {
        final var image = gray(3, 3, 10, 20, 30, 40, 50, 60, 70, 80, 95);
        // 455 / 9 = 50.6
        assertEquals(0xFF333333, type.create().apply(new Convolution(ONES), image).argb(1, 1));
    }

    @ParameterizedTest
    @EnumSource
    void theMatrixIsNotMirrored(final EngineType type) {
        final var rightNeighbor = new Convolution(Matrix.of(0, 0, 0, 0, 0, 1, 0, 0, 0));
        assertEquals(gray(3, 1, 20, 30, 30), type.create().apply(rightNeighbor, gray(3, 1, 10, 20, 30)));
        final var lowerNeighbor = new Convolution(Matrix.of(0, 0, 0, 0, 0, 0, 0, 1, 0));
        assertEquals(gray(1, 3, 20, 30, 30), type.create().apply(lowerNeighbor, gray(1, 3, 10, 20, 30)));
    }

    @ParameterizedTest
    @EnumSource
    void divisorOffsetAndLimits(final EngineType type) {
        final var step = new Convolution(Matrix.center(3), Divisor.of(-0.5), 130, EdgeMode.REPEAT, 1, true);
        // 130 - 2 * value
        assertEquals(gray(3, 1, 130, 110, 0), type.create().apply(step, gray(3, 1, 0, 10, 100)));
    }

    @ParameterizedTest
    @EnumSource
    void theGradientCombinesBothDirections(final EngineType type) {
        final var x = Matrix.of(0, 0, 0, -1, 0, 1, 0, 0, 0);
        final var y = Matrix.of(0, -1, 0, 0, 0, 0, 0, 1, 0);
        final var image = gray(3, 3, 0, 10, 0, 10, 0, 40, 0, 50, 0);
        // x = 30, y = 40
        assertEquals(0xFF323232, type.create().apply(new Gradient(x, y), image).argb(1, 1));
        assertEquals(0xFF191919,
                type.create().apply(new Gradient(x, y, 2, EdgeMode.REPEAT, 1, true), image).argb(1, 1));
    }

    @ParameterizedTest
    @EnumSource
    void colorsAreMixedAndAlphaIsKept(final EngineType type) {
        final var image = PixelImage.wrap(1, 1, new int[] {0x80102030});
        final var swap = new ColorTransform(Matrix.of(0, 0, 1, 0, 1, 0, 1, 0, 0), 1, 0, 0);
        assertEquals(0x80312010, type.create().apply(swap, image).argb(0, 0));
        final var invert = new ColorTransform(INVERT, 255, 255, 255);
        assertEquals(0x80EFDFCF, type.create().apply(invert, image).argb(0, 0));
    }

    @ParameterizedTest
    @EnumSource
    void theStrengthMixesTheLimitedResultWithTheInput(final EngineType type) {
        final var brighter = new ColorTransform(Matrix.center(3).with(1, 1, 0), 1000, 1000, 1000, 0.5, true);
        // (255 + 100) / 2 = 177.5
        assertEquals(gray(1, 1, 178), type.create().apply(brighter, gray(1, 1, 100)));
        final var none = new ColorTransform(INVERT, 255, 255, 255, 0, true);
        final var image = random(37, 3);
        assertEquals(image, type.create().apply(none, image));
    }

    @ParameterizedTest
    @EnumSource
    void theIdentityChangesNothing(final EngineType type) {
        final var image = random(61, 45);
        for (final var edge : EdgeMode.values()) {
            final var identity = new Convolution(Matrix.center(7), Divisor.AUTOMATIC, 0, edge, 1, true);
            assertEquals(image, type.create().apply(identity, image));
        }
    }

    @ParameterizedTest
    @EnumSource
    void aChainRoundsBetweenItsStepsAndSkipsDisabledOnes(final EngineType type) {
        final var half = new ColorTransform(Matrix.of(0.5, 0, 0, 0, 0.5, 0, 0, 0, 0.5), 0, 0, 0);
        final var twice = new ColorTransform(Matrix.of(2, 0, 0, 0, 2, 0, 0, 0, 2), 0, 0, 0);
        final var disabled = new ColorTransform(INVERT, 255, 255, 255, 1, false);
        // 101 / 2 = 50.5, rounded to 51
        assertEquals(gray(1, 1, 102), type.create().apply(new Chain(half, disabled, twice), gray(1, 1, 101)));
        final var image = gray(1, 1, 1);
        assertSame(image, type.create().apply(new Chain(disabled), image));
    }

    @ParameterizedTest
    @EnumSource
    void allStepsMatchTheReference(final EngineType type) {
        final var engine = type.create();
        for (final var size : SIZES) {
            final var image = random(size[0], size[1]);
            final var copy = PixelImage.wrap(image.width(), image.height(), image.pixels().clone());
            for (final var step : steps()) {
                assertEquals(Reference.apply(step, image), engine.apply(step, image),
                        () -> type + " " + image + " " + step);
            }
            assertEquals(copy, image, "the source must not change");
        }
    }

    @Test
    void bothEnginesTreatSumsWithoutLimitsTheSame() {
        final var image = random(37, 5);
        // the sums become infinite or, as a difference of infinite values, no number
        final var huge = Matrix.center(3).with(0, 0, 1e38).with(0, 2, -1e38).with(2, 0, 3e38).with(2, 2, -3e38);
        for (final var step : List.of(
                new Convolution(huge, Divisor.of(1e-3), 0, EdgeMode.REPEAT, 0.5, true),
                new Gradient(huge, huge, 1e-3, EdgeMode.BLACK, 1, true),
                new ColorTransform(huge, 0, 3e38, -3e38, 0.5, true))) {
            assertEquals(EngineType.JAVA.create().apply(step, image), EngineType.VECTOR.create().apply(step, image),
                    step::toString);
        }
    }

    private static List<Step> steps() {
        final var random = new Random(2);
        final var steps = new ArrayList<Step>();
        for (final var size : new int[] {3, 5, 7}) {
            for (final var edge : EdgeMode.values()) {
                final var first = randomMatrix(random, size);
                final var second = randomMatrix(random, size);
                steps.add(new Convolution(first, Divisor.AUTOMATIC, 0, edge, 1, true));
                steps.add(new Convolution(first, Divisor.of(size * 1.7), 127.3, edge, 0.3, true));
                steps.add(new Gradient(first, second, size, edge, 0.8, true));
            }
        }
        steps.add(new ColorTransform(randomMatrix(random, 3), 12.5, -30, 0.1));
        steps.add(new ColorTransform(randomMatrix(random, 3), 100, 0, 200, 0.6, true));
        return steps;
    }

    private static Matrix randomMatrix(final Random random, final int size) {
        return Matrix.of(random.doubles((long) size * size, -1, 1.5).toArray());
    }

    private static PixelImage random(final int width, final int height) {
        return PixelImage.wrap(width, height, new Random(1).ints((long) width * height).toArray());
    }

    private static PixelImage gray(final int width, final int height, final int... values) {
        final var pixels = new int[values.length];
        for (var i = 0; i < values.length; i++) {
            pixels[i] = 0xFF000000 | values[i] * 0x010101;
        }
        return PixelImage.wrap(width, height, pixels);
    }
}
