package name.ulbricht.pixelmatrix.engine;

import java.util.Arrays;

import name.ulbricht.pixelmatrix.matrix.EdgeMode;

/// The rows of an image a matrix covers, as `float` and extended beyond the edges of the image.
///
/// The window moves down row by row and reads each row only once.
final class RowWindow {

    private final Engine engine;
    private final PixelImage image;
    private final int size;
    private final EdgeMode edge;
    /// By row, then by channel; the top row of the window comes first.
    private final float[][][] buffers;
    /// The same arrays by channel, then by row.
    private final float[][][] channels;
    /// The last row that was read; none at the start.
    private int bottom = Integer.MIN_VALUE;

    RowWindow(final Engine engine, final PixelImage image, final int size, final EdgeMode edge) {
        this.engine = engine;
        this.image = image;
        this.size = size;
        this.edge = edge;
        this.buffers = new float[size][3][image.width() + size - 1];
        this.channels = new float[3][size][];
    }

    /// Places the center of the window on a row.
    void moveTo(final int y) {
        final var radius = this.size / 2;
        final var first = this.bottom == y + radius - 1 ? y + radius : y - radius;
        for (var row = first; row <= y + radius; row++) {
            final var recycled = this.buffers[0];
            System.arraycopy(this.buffers, 1, this.buffers, 0, this.size - 1);
            this.buffers[this.size - 1] = recycled;
            read(row, recycled);
        }
        this.bottom = y + radius;
        for (var channel = 0; channel < 3; channel++) {
            for (var row = 0; row < this.size; row++) {
                this.channels[channel][row] = this.buffers[row][channel];
            }
        }
    }

    /// The rows of one channel from top to bottom; index 0 is as many columns left of the image as the radius.
    float[][] rows(final int channel) {
        return this.channels[channel];
    }

    private void read(final int y, final float[][] target) {
        final var row = this.edge.resolve(y, this.image.height());
        if (row == EdgeMode.OUTSIDE) {
            for (final var channel : target) {
                Arrays.fill(channel, 0);
            }
            return;
        }
        final var width = this.image.width();
        final var radius = this.size / 2;
        this.engine.unpack(this.image.pixels(), row * width, target, radius, 0, width);
        for (var distance = 1; distance <= radius; distance++) {
            extend(target, radius - distance, this.edge.resolve(-distance, width));
            extend(target, radius + width - 1 + distance, this.edge.resolve(width - 1 + distance, width));
        }
    }

    private void extend(final float[][] target, final int index, final int column) {
        for (final var channel : target) {
            channel[index] = column == EdgeMode.OUTSIDE ? 0 : channel[this.size / 2 + column];
        }
    }
}
