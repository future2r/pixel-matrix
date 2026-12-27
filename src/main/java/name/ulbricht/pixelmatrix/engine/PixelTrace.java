package name.ulbricht.pixelmatrix.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;
import java.util.stream.IntStream;

import name.ulbricht.pixelmatrix.matrix.ColorTransform;
import name.ulbricht.pixelmatrix.matrix.Convolution;
import name.ulbricht.pixelmatrix.matrix.EdgeMode;
import name.ulbricht.pixelmatrix.matrix.Gradient;
import name.ulbricht.pixelmatrix.matrix.Matrix;
import name.ulbricht.pixelmatrix.matrix.Step;

/// How a step calculates one color channel of a single pixel. The result is the same as that of the engines.
///
/// @param samples   what is weighted: the neighbors row by row, or red, green and blue for a color step
/// @param sum       the sum of the weighted samples
/// @param secondSum the sum for the vertical matrix of a gradient, otherwise 0
/// @param divisor   the divisor, 1 for a color step
/// @param offset    the offset, 0 for a gradient
/// @param value     the calculated value before it is limited, mixed and rounded
/// @param input     the value of the channel before the step
/// @param result    the value of the channel after the step
public record PixelTrace(List<Sample> samples, float sum, float secondSum, float divisor, float offset, float value,
                         int input, int result) {

    /// Copies the list.
    public PixelTrace {
        samples = List.copyOf(samples);
    }

    /// One weighted value.
    ///
    /// @param argb         the color of the pixel it comes from; black outside of the image if the edge is black
    /// @param value        the value of the color channel
    /// @param weight       the number in the matrix
    /// @param secondWeight the number in the vertical matrix of a gradient, otherwise 0
    public record Sample(int argb, int value, double weight, double secondWeight) {
    }

    /// Calculates a pixel.
    ///
    /// @param step    the step, even if it is not enabled
    /// @param source  the image the step starts with
    /// @param x       the column of the pixel
    /// @param y       the row of the pixel
    /// @param channel the color channel: 0 for red, 1 for green, 2 for blue
    /// @return the calculation
    public static PixelTrace of(final Step step, final PixelImage source, final int x, final int y,
            final int channel) {
        final var target = new Target(source, x, y, channel);
        return switch (step) {
            case final Convolution convolution -> trace(convolution, target);
            case final Gradient gradient -> trace(gradient, target);
            case final ColorTransform color -> trace(color, target);
        };
    }

    private static PixelTrace trace(final Convolution step, final Target target) {
        final var matrix = step.matrix();
        final var samples = samples(matrix, target, step.edge(), (_, _) -> 0);
        final var sum = sum(samples, Sample::weight);
        final var divisor = (float) step.divisor().valueFor(matrix);
        final var offset = (float) step.offset();
        final var value = sum / divisor + offset;
        return new PixelTrace(samples, sum, 0, divisor, offset, value, target.input(), target.finish(value, step));
    }

    private static PixelTrace trace(final Gradient step, final Target target) {
        final var samples = samples(step.horizontal(), target, step.edge(), step.vertical()::value);
        final var x = sum(samples, Sample::weight);
        final var y = sum(samples, Sample::secondWeight);
        final var divisor = (float) step.divisor();
        final var value = (float) Math.sqrt(x * x + y * y) / divisor;
        return new PixelTrace(samples, x, y, divisor, 0, value, target.input(), target.finish(value, step));
    }

    private static PixelTrace trace(final ColorTransform step, final Target target) {
        final var pixel = target.argb();
        final var samples = IntStream.range(0, 3)
                .mapToObj(i -> new Sample(pixel, channel(pixel, i), step.matrix().value(target.channel(), i), 0))
                .toList();
        final var sum = sum(samples, Sample::weight);
        final var offset = (float) switch (target.channel()) {
            case 0 -> step.redOffset();
            case 1 -> step.greenOffset();
            default -> step.blueOffset();
        };
        final var value = sum + offset;
        return new PixelTrace(samples, sum, 0, 1, offset, value, target.input(), target.finish(value, step));
    }

    /// The color channel of the pixel that is calculated.
    private record Target(PixelImage source, int x, int y, int channel) {

        int argb() {
            return this.source.argb(this.x, this.y);
        }

        /// The value of the channel before the step.
        int input() {
            return PixelTrace.channel(argb(), this.channel);
        }

        /// The color of a neighbor; black if there is none.
        int neighbor(final int deltaX, final int deltaY, final EdgeMode edge) {
            final var column = edge.resolve(this.x + deltaX, this.source.width());
            final var row = edge.resolve(this.y + deltaY, this.source.height());
            return column == EdgeMode.OUTSIDE || row == EdgeMode.OUTSIDE ? 0xFF000000 : this.source.argb(column, row);
        }

        /// The value of the channel after the step.
        int finish(final float value, final Step step) {
            return JavaEngine.finish(value, input(), (float) step.strength());
        }
    }

    /// The numbers of a matrix by row and column.
    @FunctionalInterface
    private interface Weights {

        double value(int row, int column);
    }

    private static List<Sample> samples(final Matrix matrix, final Target target, final EdgeMode edge,
            final Weights secondWeights) {
        final var samples = new ArrayList<Sample>();
        for (var row = 0; row < matrix.size(); row++) {
            for (var column = 0; column < matrix.size(); column++) {
                final var pixel = target.neighbor(column - matrix.radius(), row - matrix.radius(), edge);
                samples.add(new Sample(pixel, channel(pixel, target.channel()), matrix.value(row, column),
                        secondWeights.value(row, column)));
            }
        }
        return samples;
    }

    // as float and in this order, as the engines do it
    private static float sum(final List<Sample> samples, final ToDoubleFunction<Sample> weight) {
        var sum = 0f;
        for (final var sample : samples) {
            sum += sample.value() * (float) weight.applyAsDouble(sample);
        }
        return sum;
    }

    private static int channel(final int argb, final int channel) {
        return argb >> 16 - 8 * channel & 0xFF;
    }
}
