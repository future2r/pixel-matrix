package name.ulbricht.pixelmatrix.engine;

import name.ulbricht.pixelmatrix.matrix.ColorTransform;
import name.ulbricht.pixelmatrix.matrix.Convolution;
import name.ulbricht.pixelmatrix.matrix.EdgeMode;
import name.ulbricht.pixelmatrix.matrix.Gradient;
import name.ulbricht.pixelmatrix.matrix.Matrix;
import name.ulbricht.pixelmatrix.matrix.Step;

/// Calculates pixel by pixel, as simply as possible: the yardstick for the engines.
final class Reference {

    private Reference() {
    }

    static PixelImage apply(final Step step, final PixelImage source) {
        final var target = new int[source.width() * source.height()];
        for (var y = 0; y < source.height(); y++) {
            for (var x = 0; x < source.width(); x++) {
                final var pixel = source.argb(x, y);
                var result = pixel >>> 24;
                for (var channel = 0; channel < 3; channel++) {
                    final var value = Math.clamp(calculate(step, source, x, y, channel), 0f, 255f);
                    final var strength = (float) step.strength();
                    final var mixed = value * strength + channel(pixel, channel) * (1 - strength);
                    result = result << 8 | (int) (mixed + 0.5f);
                }
                target[y * source.width() + x] = result;
            }
        }
        return PixelImage.wrap(source.width(), source.height(), target);
    }

    private static float calculate(final Step step, final PixelImage source, final int x, final int y,
            final int channel) {
        return switch (step) {
            case final Convolution convolution -> {
                final var sum = sum(convolution.matrix(), convolution.edge(), source, x, y, channel);
                yield sum / (float) convolution.divisor().valueFor(convolution.matrix())
                        + (float) convolution.offset();
            }
            case final Gradient gradient -> {
                final var first = sum(gradient.horizontal(), gradient.edge(), source, x, y, channel);
                final var second = sum(gradient.vertical(), gradient.edge(), source, x, y, channel);
                yield (float) Math.sqrt(first * first + second * second) / (float) gradient.divisor();
            }
            case final ColorTransform color -> {
                final var pixel = source.argb(x, y);
                final var offsets = new double[] {color.redOffset(), color.greenOffset(), color.blueOffset()};
                yield channel(pixel, 0) * (float) color.matrix().value(channel, 0)
                        + channel(pixel, 1) * (float) color.matrix().value(channel, 1)
                        + channel(pixel, 2) * (float) color.matrix().value(channel, 2)
                        + (float) offsets[channel];
            }
        };
    }

    private static float sum(final Matrix matrix, final EdgeMode edge, final PixelImage source, final int x,
            final int y, final int channel) {
        var sum = 0f;
        for (var row = 0; row < matrix.size(); row++) {
            for (var column = 0; column < matrix.size(); column++) {
                final var sourceX = edge.resolve(x + column - matrix.radius(), source.width());
                final var sourceY = edge.resolve(y + row - matrix.radius(), source.height());
                if (sourceX != EdgeMode.OUTSIDE && sourceY != EdgeMode.OUTSIDE) {
                    sum += channel(source.argb(sourceX, sourceY), channel) * (float) matrix.value(row, column);
                }
            }
        }
        return sum;
    }

    private static int channel(final int pixel, final int channel) {
        return pixel >> 16 - 8 * channel & 0xFF;
    }
}
