package name.ulbricht.pixelmatrix.engine;

import java.util.ArrayList;
import java.util.List;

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
        final var input = channel(source.argb(x, y), channel);
        return switch (step) {
            case final Convolution convolution -> {
                final var samples = samples(convolution.matrix(), null, convolution.edge(), source, x, y, channel);
                final var sum = sum(samples);
                final var divisor = (float) convolution.divisor().valueFor(convolution.matrix());
                final var offset = (float) convolution.offset();
                yield finished(step, samples, sum, 0, divisor, offset, sum / divisor + offset, input);
            }
            case final Gradient gradient -> {
                final var samples = samples(gradient.horizontal(), gradient.vertical(), gradient.edge(), source, x, y,
                        channel);
                final var first = sum(samples);
                final var second = secondSum(samples);
                final var divisor = (float) gradient.divisor();
                yield finished(step, samples, first, second, divisor, 0,
                        (float) Math.sqrt(first * first + second * second) / divisor, input);
            }
            case final ColorTransform color -> {
                final var samples = new ArrayList<Sample>();
                final var pixel = source.argb(x, y);
                for (var i = 0; i < 3; i++) {
                    samples.add(new Sample(pixel, channel(pixel, i), color.matrix().value(channel, i), 0));
                }
                final var sum = sum(samples);
                final var offset = (float) switch (channel) {
                    case 0 -> color.redOffset();
                    case 1 -> color.greenOffset();
                    default -> color.blueOffset();
                };
                yield finished(step, samples, sum, 0, 1, offset, sum + offset, input);
            }
        };
    }

    private static PixelTrace finished(final Step step, final List<Sample> samples, final float sum,
            final float secondSum, final float divisor, final float offset, final float value, final int input) {
        return new PixelTrace(samples, sum, secondSum, divisor, offset, value, input,
                JavaEngine.finish(value, input, (float) step.strength()));
    }

    private static List<Sample> samples(final Matrix matrix, final Matrix second, final EdgeMode edge,
            final PixelImage source, final int x, final int y, final int channel) {
        final var samples = new ArrayList<Sample>();
        for (var row = 0; row < matrix.size(); row++) {
            for (var column = 0; column < matrix.size(); column++) {
                final var sourceX = edge.resolve(x + column - matrix.radius(), source.width());
                final var sourceY = edge.resolve(y + row - matrix.radius(), source.height());
                final var pixel = sourceX == EdgeMode.OUTSIDE || sourceY == EdgeMode.OUTSIDE
                        ? 0xFF000000 : source.argb(sourceX, sourceY);
                samples.add(new Sample(pixel, channel(pixel, channel), matrix.value(row, column),
                        second == null ? 0 : second.value(row, column)));
            }
        }
        return samples;
    }

    // as float and in this order, as the engines do it
    private static float sum(final List<Sample> samples) {
        var sum = 0f;
        for (final var sample : samples) {
            sum += sample.value() * (float) sample.weight();
        }
        return sum;
    }

    private static float secondSum(final List<Sample> samples) {
        var sum = 0f;
        for (final var sample : samples) {
            sum += sample.value() * (float) sample.secondWeight();
        }
        return sum;
    }

    private static int channel(final int argb, final int channel) {
        return argb >> 16 - 8 * channel & 0xFF;
    }
}
