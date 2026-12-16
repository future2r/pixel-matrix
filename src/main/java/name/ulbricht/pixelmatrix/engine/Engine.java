package name.ulbricht.pixelmatrix.engine;

import java.util.stream.IntStream;

import name.ulbricht.pixelmatrix.matrix.Chain;
import name.ulbricht.pixelmatrix.matrix.ColorTransform;
import name.ulbricht.pixelmatrix.matrix.Convolution;
import name.ulbricht.pixelmatrix.matrix.Gradient;
import name.ulbricht.pixelmatrix.matrix.Step;

/// Applies steps to images, on all processor cores.
///
/// This class divides an image into bands of rows and walks through them; subclasses calculate single rows.
/// All of them must deliver identical pixels, so they add in the same order, without fused multiply-add.
/// Engines have no state and can be used by several threads.
public abstract sealed class Engine permits JavaEngine {

    private static final int MIN_BAND_HEIGHT = 16;
    private static final int BANDS_PER_PROCESSOR = 4;

    /// For subclasses.
    Engine() {
    }

    /// Applies all enabled steps of a chain, one after the other.
    ///
    /// @param chain  the steps
    /// @param source the image to start with, which stays unchanged
    /// @return the result; the source itself if no step is enabled
    public final PixelImage apply(final Chain chain, final PixelImage source) {
        var image = source;
        for (final var step : chain.steps()) {
            if (step.enabled()) {
                image = apply(step, image);
            }
        }
        return image;
    }

    /// Applies one step, even if it is not enabled.
    ///
    /// @param step   the step
    /// @param source the image to start with, which stays unchanged
    /// @return the result
    public final PixelImage apply(final Step step, final PixelImage source) {
        final var target = new int[source.pixels().length];
        final var height = source.height();
        final var bands = BANDS_PER_PROCESSOR * Runtime.getRuntime().availableProcessors();
        final var bandHeight = Math.max(MIN_BAND_HEIGHT, Math.ceilDiv(height, bands));
        IntStream.range(0, Math.ceilDiv(height, bandHeight)).parallel().forEach(band -> {
            final var begin = band * bandHeight;
            final var end = Math.min(height, begin + bandHeight);
            switch (step) {
                case final Convolution convolution -> convolve(convolution, source, target, begin, end);
                case final Gradient gradient -> gradient(gradient, source, target, begin, end);
                case final ColorTransform color -> transform(color, source, target, begin, end);
            }
        });
        return PixelImage.wrap(source.width(), height, target);
    }

    private void convolve(final Convolution step, final PixelImage source, final int[] target, final int begin,
            final int end) {
        final var width = source.width();
        final var weights = floats(step.matrix().toArray());
        final var divisor = (float) step.divisor().valueFor(step.matrix());
        final var offset = (float) step.offset();
        final var window = new RowWindow(this, source, step.matrix().size(), step.edge());
        final var result = new float[3][width];
        for (var y = begin; y < end; y++) {
            window.moveTo(y);
            for (var channel = 0; channel < 3; channel++) {
                sumRow(window.rows(channel), weights, result[channel], 0, width);
                scaleRow(result[channel], divisor, offset, 0, width);
            }
            pack(source.pixels(), y * width, result, (float) step.strength(), target, 0, width);
        }
    }

    private void gradient(final Gradient step, final PixelImage source, final int[] target, final int begin,
            final int end) {
        final var width = source.width();
        final var horizontal = floats(step.horizontal().toArray());
        final var vertical = floats(step.vertical().toArray());
        final var window = new RowWindow(this, source, step.horizontal().size(), step.edge());
        final var result = new float[3][width];
        final var other = new float[width];
        for (var y = begin; y < end; y++) {
            window.moveTo(y);
            for (var channel = 0; channel < 3; channel++) {
                sumRow(window.rows(channel), horizontal, result[channel], 0, width);
                sumRow(window.rows(channel), vertical, other, 0, width);
                magnitudeRow(result[channel], other, (float) step.divisor(), 0, width);
            }
            pack(source.pixels(), y * width, result, (float) step.strength(), target, 0, width);
        }
    }

    private void transform(final ColorTransform step, final PixelImage source, final int[] target, final int begin,
            final int end) {
        final var width = source.width();
        final var weights = floats(step.matrix().toArray());
        final var offsets = floats(step.redOffset(), step.greenOffset(), step.blueOffset());
        final var input = new float[3][width];
        final var result = new float[3][width];
        for (var y = begin; y < end; y++) {
            unpack(source.pixels(), y * width, input, 0, 0, width);
            for (var channel = 0; channel < 3; channel++) {
                mixRow(input, weights, 3 * channel, offsets[channel], result[channel], 0, width);
            }
            pack(source.pixels(), y * width, result, (float) step.strength(), target, 0, width);
        }
    }

    private static float[] floats(final double... values) {
        final var floats = new float[values.length];
        for (var i = 0; i < values.length; i++) {
            floats[i] = (float) values[i];
        }
        return floats;
    }

    /// Splits pixels into red, green and blue.
    ///
    /// @param pixels   the pixels of the image
    /// @param offset   the index of the first pixel of the row
    /// @param channels the target for red, green and blue
    /// @param shift    the index in the target for column 0
    /// @param from     the first column
    /// @param to       the column after the last one
    abstract void unpack(int[] pixels, int offset, float[][] channels, int shift, int from, int to);

    /// Calculates the weighted sums of the neighbors of a row.
    ///
    /// @param rows    the rows around the target row, extended by the radius of the matrix on both sides
    /// @param weights the matrix, row by row
    /// @param target  the sums
    /// @param from    the first column
    /// @param to      the column after the last one
    abstract void sumRow(float[][] rows, float[] weights, float[] target, int from, int to);

    /// Replaces each value by value / divisor + offset.
    abstract void scaleRow(float[] values, float divisor, float offset, int from, int to);

    /// Replaces each value x by √(x² + y²) / divisor.
    abstract void magnitudeRow(float[] x, float[] y, float divisor, int from, int to);

    /// Calculates one color channel from all three; its weights start at the given index.
    abstract void mixRow(float[][] input, float[] weights, int index, float offset, float[] target, int from, int to);

    /// Limits the result to 0 to 255, mixes it with the source and rounds it; alpha comes from the source.
    ///
    /// @param source   the pixels of the source image
    /// @param offset   the index of the first pixel of the row, in the source and in the target
    /// @param result   red, green and blue of the result
    /// @param strength the share of the result, from 0 to 1
    /// @param target   the pixels of the target image
    /// @param from     the first column
    /// @param to       the column after the last one
    abstract void pack(int[] source, int offset, float[][] result, float strength, int[] target, int from, int to);
}
