package name.ulbricht.pixelmatrix.engine;

import java.util.Arrays;

/// Calculates with plain Java.
///
/// The inner loops run over the columns, because the JIT compiler can vectorize them in this form.
sealed class JavaEngine extends Engine permits VectorEngine {

    @Override
    void unpack(final int[] pixels, final int offset, final float[][] channels, final int shift, final int from,
            final int to) {
        final var red = channels[0];
        final var green = channels[1];
        final var blue = channels[2];
        for (var x = from; x < to; x++) {
            final var pixel = pixels[offset + x];
            red[shift + x] = pixel >> 16 & 0xFF;
            green[shift + x] = pixel >> 8 & 0xFF;
            blue[shift + x] = pixel & 0xFF;
        }
    }

    @Override
    void sumRow(final float[][] rows, final float[] weights, final float[] target, final int from, final int to) {
        final var size = rows.length;
        Arrays.fill(target, from, to, 0);
        for (var i = 0; i < weights.length; i++) {
            addWeighted(rows[i / size], i % size, weights[i], target, from, to);
        }
    }

    private static void addWeighted(final float[] row, final int shift, final float weight, final float[] target,
            final int from, final int to) {
        for (var x = from; x < to; x++) {
            target[x] += row[x + shift] * weight;
        }
    }

    @Override
    void scaleRow(final float[] values, final float divisor, final float offset, final int from, final int to) {
        for (var x = from; x < to; x++) {
            values[x] = values[x] / divisor + offset;
        }
    }

    @Override
    void magnitudeRow(final float[] x, final float[] y, final float divisor, final int from, final int to) {
        for (var i = from; i < to; i++) {
            x[i] = (float) Math.sqrt(x[i] * x[i] + y[i] * y[i]) / divisor;
        }
    }

    @Override
    void mixRow(final float[][] input, final float[] weights, final int index, final float offset,
            final float[] target, final int from, final int to) {
        final var red = input[0];
        final var green = input[1];
        final var blue = input[2];
        final var redWeight = weights[index];
        final var greenWeight = weights[index + 1];
        final var blueWeight = weights[index + 2];
        for (var x = from; x < to; x++) {
            target[x] = red[x] * redWeight + green[x] * greenWeight + blue[x] * blueWeight + offset;
        }
    }

    @Override
    void pack(final int[] source, final int offset, final float[][] result, final float strength,
            final int[] target, final int from, final int to) {
        final var red = result[0];
        final var green = result[1];
        final var blue = result[2];
        for (var x = from; x < to; x++) {
            final var pixel = source[offset + x];
            target[offset + x] = pixel & 0xFF000000
                    | finish(red[x], pixel >> 16 & 0xFF, strength) << 16
                    | finish(green[x], pixel >> 8 & 0xFF, strength) << 8
                    | finish(blue[x], pixel & 0xFF, strength);
        }
    }

    private static int finish(final float value, final int input, final float strength) {
        final var limited = Math.min(Math.max(value, 0f), 255f);
        return (int) (limited * strength + input * (1 - strength) + 0.5f);
    }
}
